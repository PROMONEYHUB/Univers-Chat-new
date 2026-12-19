package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.SignalCellularConnectedNoInternet0Bar
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.ui.components.ImageUtils
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AvatarToneClay
import com.example.ui.theme.AvatarToneIndigo
import com.example.ui.theme.AvatarToneSage
import com.example.ui.theme.AvatarToneSlate
import com.example.ui.theme.AvatarToneSteelBlue
import com.example.ui.theme.AvatarToneTeal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val FallbackDominantTones = listOf(
    AvatarToneSteelBlue,
    AvatarToneSlate,
    AvatarToneSage,
    AvatarToneIndigo,
    AvatarToneClay,
    AvatarToneTeal
)

val CallDarkStageBottom = Color(0xFF090C12)
val CallButtonNeutralDark = Color(0xFF232834)
val CallButtonActiveSurface = Color(0xFFF8FAFC)
val CallButtonActiveContent = Color(0xFF0F172A)
val CallButtonEndRed = Color(0xFFE53935)
val CallButtonAcceptGreen = Color(0xFF22C55E)
val CallBannerPoorAmber = Color(0xFFF59E0B)
val CallBannerReconnectRed = Color(0xFFEF4444)

private enum class PipCorner {
    TOP_START, TOP_END, BOTTOM_START, BOTTOM_END
}

/**
 * Extracts a static dark-adapted dominant color from the peer's avatar photo URL or deterministic
 * name fallback without any continuous blur pass.
 */
@Composable
fun rememberAvatarDominantColor(
    name: String,
    photoUrl: String?
): Color {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val fallbackColor = remember(name) {
        val idx = name.hashCode().absoluteValue % FallbackDominantTones.size
        FallbackDominantTones[idx]
    }

    val extracted by produceState(
        initialValue = fallbackColor,
        key1 = photoUrl,
        key2 = name,
        key3 = isPreview
    ) {
        if (isPreview || photoUrl.isNullOrBlank()) {
            value = fallbackColor
            return@produceState
        }

        val sampled = if (ImageUtils.isDataUri(photoUrl)) {
            withContext(Dispatchers.Default) {
                val bmp = ImageUtils.decodeDataUriToBitmap(photoUrl, maxTargetPx = 48)
                bmp?.let { extractDominantColorFromBitmap(it) }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(photoUrl)
                        .size(48, 48)
                        .allowHardware(false)
                        .build()
                    val result = context.imageLoader.execute(request) as? SuccessResult
                    val bmp = (result?.drawable as? BitmapDrawable)?.bitmap
                    bmp?.let { extractDominantColorFromBitmap(it) }
                }.getOrNull()
            }
        }

        value = sampled ?: fallbackColor
    }

    return remember(extracted) {
        // Darken into a rich, calm call-stage background while preserving hue identity
        lerp(extracted, CallDarkStageBottom, 0.56f)
    }
}

private fun extractDominantColorFromBitmap(bitmap: Bitmap): Color? {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    val stepX = (bitmap.width / 12).coerceAtLeast(1)
    val stepY = (bitmap.height / 12).coerceAtLeast(1)

    var vibrantR = 0L
    var vibrantG = 0L
    var vibrantB = 0L
    var vibrantCount = 0L

    var fallbackR = 0L
    var fallbackG = 0L
    var fallbackB = 0L
    var fallbackCount = 0L

    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val pixel = bitmap.getPixel(x, y)
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha >= 128) {
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val saturation = if (maxCh == 0) 0f else (maxCh - minCh).toFloat() / maxCh.toFloat()
                val luma = (0.299f * r + 0.587f * g + 0.114f * b)

                fallbackR += r
                fallbackG += g
                fallbackB += b
                fallbackCount++

                if (saturation >= 0.22f && luma in 28f..220f) {
                    vibrantR += r
                    vibrantG += g
                    vibrantB += b
                    vibrantCount++
                }
            }
            x += stepX
        }
        y += stepY
    }

    return when {
        vibrantCount > 0L -> Color(
            red = (vibrantR / vibrantCount).toInt().coerceIn(0, 255),
            green = (vibrantG / vibrantCount).toInt().coerceIn(0, 255),
            blue = (vibrantB / vibrantCount).toInt().coerceIn(0, 255)
        )
        fallbackCount > 0L -> Color(
            red = (fallbackR / fallbackCount).toInt().coerceIn(0, 255),
            green = (fallbackG / fallbackCount).toInt().coerceIn(0, 255),
            blue = (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
        )
        else -> null
    }
}

/**
 * Static dominant-color dark background for connected voice & call stages (zero continuous blur).
 */
@Composable
fun CallDominantDarkBackdrop(
    dominantColor: Color,
    modifier: Modifier = Modifier
) {
    val topColor = remember(dominantColor) {
        lerp(dominantColor, Color.Black, 0.24f)
    }
    val midColor = remember(dominantColor) {
        lerp(dominantColor, CallDarkStageBottom, 0.65f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topColor, midColor, CallDarkStageBottom)
                )
            )
    )
}

/**
 * Incoming call avatar stage: large avatar with a single slow pulsing ring (1.8s).
 * Ringing state animates the ring only (cheap animation; avatar remains static).
 */
@Composable
fun IncomingPulsingAvatarStage(
    name: String,
    photoUrl: String?,
    ringColor: Color = Color.White,
    avatarSize: Dp = 132.dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val ringSize = avatarSize * 1.95f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(ringSize)
    ) {
        if (!reduceMotion) {
            val transition = rememberInfiniteTransition(label = "incoming_rings_transition")
            val cycleMs = 2400
            val ringProgresses = listOf(0, 800, 1600).map { delayMs ->
                transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = cycleMs, easing = LinearEasing),
                        initialStartOffset = androidx.compose.animation.core.StartOffset(delayMs),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "incoming_ring_progress_$delayMs"
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = avatarSize.toPx() / 2f
                ringProgresses.forEach { state ->
                    val progress = state.value
                    val scale = 1f + 0.9f * progress // 1.0 -> 1.9
                    val ringAlpha = (1f - progress) * 0.50f // 50% -> 0%
                    drawCircle(
                        color = ringColor.copy(alpha = ringAlpha),
                        radius = baseRadius * scale,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = (avatarSize.toPx() / 2f) + 12.dp.toPx()
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = baseRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        UserAvatar(
            name = name,
            photoUrl = photoUrl,
            size = avatarSize,
            showPresence = false,
            showGlassRing = true
        )
    }
}

/**
 * Connected voice & outgoing avatar stage with an audio-level ring around the avatar
 * throttled to 10 updates per second (100ms).
 */
@Composable
fun AudioLevelAvatarStage(
    name: String,
    photoUrl: String?,
    audioLevelFlow: StateFlow<Float>?,
    isAudioActive: Boolean,
    ringAccentColor: Color,
    staticAudioLevel: Float = 0f,
    avatarSize: Dp = 132.dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    var throttledLevel by remember { mutableFloatStateOf(staticAudioLevel.coerceIn(0f, 1f)) }
    var lastUpdateUptimeMs by remember { mutableLongStateOf(0L) }

    if (audioLevelFlow != null) {
        LaunchedEffect(audioLevelFlow, isAudioActive) {
            if (!isAudioActive) {
                throttledLevel = 0f
                return@LaunchedEffect
            }
            audioLevelFlow.collect { raw ->
                val now = SystemClock.uptimeMillis()
                if (now - lastUpdateUptimeMs >= 100L) {
                    lastUpdateUptimeMs = now
                    throttledLevel = raw.coerceIn(0f, 1f)
                }
            }
        }
    } else {
        LaunchedEffect(staticAudioLevel, isAudioActive) {
            throttledLevel = if (isAudioActive) staticAudioLevel.coerceIn(0f, 1f) else 0f
        }
    }

    val animatedLevel by animateFloatAsState(
        targetValue = if (isAudioActive && !reduceMotion) throttledLevel else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "avatar_audio_level"
    )

    val stageSize = avatarSize + 68.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(stageSize)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val avatarRadius = avatarSize.toPx() / 2f
            val baseHaloRadius = avatarRadius + 6.dp.toPx()
            val dynamicExpand = 22.dp.toPx() * animatedLevel
            val levelRadius = baseHaloRadius + dynamicExpand
            val ringAlpha = (0.14f + animatedLevel * 0.56f).coerceIn(0f, 0.72f)
            val strokePx = (2.dp + 3.dp * animatedLevel).toPx()

            if (animatedLevel > 0.02f) {
                drawCircle(
                    color = ringAccentColor.copy(alpha = (animatedLevel * 0.14f).coerceIn(0f, 0.16f)),
                    radius = levelRadius + 4.dp.toPx(),
                    center = center
                )
            }

            drawCircle(
                color = ringAccentColor.copy(alpha = ringAlpha),
                radius = levelRadius,
                center = center,
                style = Stroke(width = strokePx)
            )
        }

        UserAvatar(
            name = name,
            photoUrl = photoUrl,
            size = avatarSize,
            showPresence = false,
            showGlassRing = true
        )
    }
}

/**
 * Status text with smooth animated dots ("Calling...", "Ringing...") without layout jitter.
 */
@Composable
fun AnimatedDotsStatusText(
    baseLabel: String,
    style: TextStyle,
    color: Color,
    animateDots: Boolean = true,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isPreview = LocalInspectionMode.current
    var dotCount by remember(baseLabel) { mutableIntStateOf(3) }

    LaunchedEffect(baseLabel, animateDots, reduceMotion, isPreview) {
        if (!animateDots || reduceMotion || isPreview) {
            dotCount = 3
            return@LaunchedEffect
        }
        var step = 1
        while (isActive) {
            dotCount = step
            delay(420L)
            step = (step % 3) + 1
        }
    }

    val annotated = remember(baseLabel, dotCount, color) {
        buildAnnotatedString {
            append(baseLabel)
            for (i in 0 until 3) {
                val dotAlpha = if (i < dotCount) 1f else 0.18f
                withStyle(SpanStyle(color = color.copy(alpha = color.alpha * dotAlpha))) {
                    append(".")
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Non-blocking banner for Poor Connection and Reconnecting states.
 */
@Composable
fun CallConnectionStatusBanner(
    isReconnecting: Boolean,
    isPoorConnection: Boolean,
    modifier: Modifier = Modifier
) {
    val visible = isReconnecting || isPoorConnection
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(durationMillis = 200, easing = FastOutSlowInEasing)) { -it / 2 },
        exit = fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(durationMillis = 160, easing = FastOutSlowInEasing)) { -it / 2 },
        modifier = modifier
    ) {
        val accent = if (isReconnecting) CallBannerReconnectRed else CallBannerPoorAmber
        val icon = if (isReconnecting) {
            Icons.Rounded.SyncProblem
        } else {
            Icons.Rounded.SignalCellularConnectedNoInternet0Bar
        }
        val text = if (isReconnecting) {
            stringResource(R.string.call_reconnecting_banner)
        } else {
            stringResource(R.string.call_poor_connection_banner)
        }
        val tag = if (isReconnecting) "call_reconnecting_banner" else "call_poor_connection_banner"

        Surface(
            shape = CircleShape,
            color = Color(0xCC161A24),
            modifier = Modifier
                .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                .testTag(tag)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Call action button with 150ms scale & color transition (zero bounce).
 */
@Composable
fun CallActionToggleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    inactiveContainerColor: Color = CallButtonNeutralDark,
    inactiveIconTint: Color = Color.White,
    activeContainerColor: Color = CallButtonActiveSurface,
    activeIconTint: Color = CallButtonActiveContent,
    modifier: Modifier = Modifier
) {
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val haptics = com.example.ui.components.rememberMotionHaptics()
    var isPressed by remember { mutableStateOf(false) }

    val targetContainer = when {
        !enabled -> inactiveContainerColor.copy(alpha = 0.45f)
        active -> activeContainerColor
        else -> inactiveContainerColor
    }
    val targetTint = when {
        !enabled -> inactiveIconTint.copy(alpha = 0.42f)
        active -> activeIconTint
        else -> inactiveIconTint
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "call_btn_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "call_btn_tint"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            reduceMotion || !enabled -> 1f
            isPressed -> 0.90f
            active -> 1.04f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "call_btn_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (active && enabled) 0.55f else 0.16f),
                    shape = CircleShape
                )
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        waitForUpOrCancellation()
                        isPressed = false
                    }
                }
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        haptics.tick()
                        onClick()
                    }
                )
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (enabled) 0.86f else 0.45f),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Draggable 100x140dp rounded local video preview that snaps to the nearest corner with a spring.
 * Shows the local avatar when camera is switched off.
 */
@Composable
fun DraggableCornerPipPreview(
    localUserName: String,
    localUserPhotoUrl: String?,
    isCameraEnabled: Boolean,
    controlsVisible: Boolean,
    topSafePadding: Dp,
    bottomSafePaddingWhenControlsVisible: Dp,
    bottomSafePaddingWhenControlsHidden: Dp,
    onFlipCamera: () -> Unit,
    videoContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current

    val cardWidth = 100.dp
    val cardHeight = 140.dp
    val edgePadding = 16.dp
    val cardShape = RoundedCornerShape(16.dp)

    val bottomPaddingDp by animateFloatAsState(
        targetValue = if (controlsVisible) {
            bottomSafePaddingWhenControlsVisible.value
        } else {
            bottomSafePaddingWhenControlsHidden.value
        },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "pip_bottom_inset"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()

        val cardWPx = with(density) { cardWidth.toPx() }
        val cardHPx = with(density) { cardHeight.toPx() }
        val edgePx = with(density) { edgePadding.toPx() }
        val topPx = with(density) { topSafePadding.toPx() }
        val bottomPx = with(density) { bottomPaddingDp.dp.toPx() }

        val minX = edgePx
        val maxX = (containerW - cardWPx - edgePx).coerceAtLeast(minX)
        val minY = topPx
        val maxY = (containerH - cardHPx - bottomPx).coerceAtLeast(minY)

        fun cornerOffsetFor(corner: PipCorner): Offset = when (corner) {
            PipCorner.TOP_START -> Offset(minX, minY)
            PipCorner.TOP_END -> Offset(maxX, minY)
            PipCorner.BOTTOM_START -> Offset(minX, maxY)
            PipCorner.BOTTOM_END -> Offset(maxX, maxY)
        }

        var currentCorner by remember { mutableStateOf(PipCorner.BOTTOM_END) }
        var isDragging by remember { mutableStateOf(false) }
        var hasInitialized by remember { mutableStateOf(false) }
        val offsetAnim = remember { Animatable(Offset(maxX, maxY), Offset.VectorConverter) }

        LaunchedEffect(currentCorner, minX, maxX, minY, maxY, isDragging) {
            if (!isDragging) {
                val target = cornerOffsetFor(currentCorner)
                if (!hasInitialized) {
                    hasInitialized = true
                    offsetAnim.snapTo(target)
                } else {
                    offsetAnim.animateTo(
                        targetValue = target,
                        animationSpec = if (reduceMotion) {
                            tween(durationMillis = 150)
                        } else {
                            spring(dampingRatio = 0.68f, stiffness = 380f)
                        }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        offsetAnim.value.x.roundToInt(),
                        offsetAnim.value.y.roundToInt()
                    )
                }
                .size(width = cardWidth, height = cardHeight)
                .clip(cardShape)
                .background(Color(0xFF121620))
                .border(1.2.dp, Color.White.copy(alpha = 0.28f), cardShape)
                .pointerInput(minX, maxX, minY, maxY) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = {
                            isDragging = false
                            val pos = offsetAnim.value
                            val nearest = PipCorner.entries.minByOrNull { corner ->
                                val c = cornerOffsetFor(corner)
                                hypot((pos.x - c.x).toDouble(), (pos.y - c.y).toDouble())
                            } ?: PipCorner.BOTTOM_END
                            currentCorner = nearest
                            scope.launch {
                                offsetAnim.animateTo(
                                    targetValue = cornerOffsetFor(nearest),
                                    animationSpec = if (reduceMotion) {
                                        tween(durationMillis = 150)
                                    } else {
                                        spring(dampingRatio = 0.68f, stiffness = 380f)
                                    }
                                )
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val pos = offsetAnim.value
                            val nearest = PipCorner.entries.minByOrNull { corner ->
                                val c = cornerOffsetFor(corner)
                                hypot((pos.x - c.x).toDouble(), (pos.y - c.y).toDouble())
                            } ?: PipCorner.BOTTOM_END
                            currentCorner = nearest
                            scope.launch {
                                offsetAnim.animateTo(
                                    targetValue = cornerOffsetFor(nearest),
                                    animationSpec = if (reduceMotion) {
                                        tween(durationMillis = 150)
                                    } else {
                                        spring(dampingRatio = 0.68f, stiffness = 380f)
                                    }
                                )
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                val nextX = (offsetAnim.value.x + dragAmount.x).coerceIn(minX, maxX)
                                val nextY = (offsetAnim.value.y + dragAmount.y).coerceIn(minY, maxY)
                                offsetAnim.snapTo(Offset(nextX, nextY))
                            }
                        }
                    )
                }
                .testTag("call_local_pip_preview")
        ) {
            if (isCameraEnabled) {
                videoContent()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onFlipCamera)
                        .testTag("call_pip_flip_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Flip camera",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    UserAvatar(
                        name = localUserName,
                        photoUrl = localUserPhotoUrl,
                        size = 52.dp,
                        showPresence = false,
                        showGlassRing = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideocamOff,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.call_camera_off),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
