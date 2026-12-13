package com.example.ui.components

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared iOS-style motion physics and timing tokens.
 * Single source of truth across the Univers Chat application.
 */
object Motion {
    // Exact requested Spring physics tokens
    const val DEFAULT_DAMPING = 0.82f
    const val DEFAULT_STIFFNESS = 320f

    const val SNAPPY_DAMPING = 0.9f
    const val SNAPPY_STIFFNESS = 600f

    const val BOUNCY_DAMPING = 0.6f
    const val BOUNCY_STIFFNESS = 280f

    // Standardized duration tokens
    const val DURATION_FAST = 150
    const val DURATION_STANDARD = 250
    const val DURATION_SLOW = 400

    // Curvature
    val FluidOutEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val SoftInOutEasing = CubicBezierEasing(0.32f, 0.08f, 0.24f, 1f)

    // Spring specs
    fun <T> defaultSpring() = spring<T>(
        dampingRatio = DEFAULT_DAMPING,
        stiffness = DEFAULT_STIFFNESS
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = SNAPPY_DAMPING,
        stiffness = SNAPPY_STIFFNESS
    )

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = BOUNCY_DAMPING,
        stiffness = BOUNCY_STIFFNESS
    )

    val DefaultFloat = spring<Float>(
        dampingRatio = DEFAULT_DAMPING,
        stiffness = DEFAULT_STIFFNESS
    )

    val SnappyFloat = spring<Float>(
        dampingRatio = SNAPPY_DAMPING,
        stiffness = SNAPPY_STIFFNESS
    )

    val BouncyFloat = spring<Float>(
        dampingRatio = BOUNCY_DAMPING,
        stiffness = BOUNCY_STIFFNESS
    )

    val DefaultIntOffset = spring<IntOffset>(
        dampingRatio = DEFAULT_DAMPING,
        stiffness = DEFAULT_STIFFNESS
    )

    val SnappyIntOffset = spring<IntOffset>(
        dampingRatio = SNAPPY_DAMPING,
        stiffness = SNAPPY_STIFFNESS
    )

    val DefaultDp = spring<Dp>(
        dampingRatio = DEFAULT_DAMPING,
        stiffness = DEFAULT_STIFFNESS
    )

    fun <T> fastTween(easing: Easing = FluidOutEasing) =
        tween<T>(durationMillis = DURATION_FAST, easing = easing)

    fun <T> standardTween(easing: Easing = FluidOutEasing) =
        tween<T>(durationMillis = DURATION_STANDARD, easing = easing)

    fun <T> slowTween(easing: Easing = SoftInOutEasing) =
        tween<T>(durationMillis = DURATION_SLOW, easing = easing)
}

/**
 * CompositionLocal for accessibility "Reduce Motion" setting.
 * When true, spatial slides and springs fallback to simple zero-movement fades.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Checks system animator duration scale safely.
 */
@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
            scale == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Tappable press effect with 0.96 scale down, light dim, and snappy spring recovery.
 * Animate strictly via graphicsLayer avoiding recomposition.
 */
fun Modifier.iosPressEffect(
    pressedScale: Float = 0.96f,
    pressedAlpha: Float = 0.92f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val reduceMotion = LocalReduceMotion.current
    var isPressed by remember { mutableStateOf(false) }

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) pressedScale else 1f,
        animationSpec = Motion.SnappyFloat,
        label = "ios_press_scale"
    )

    val alphaState = animateFloatAsState(
        targetValue = if (isPressed) pressedAlpha else 1f,
        animationSpec = Motion.SnappyFloat,
        label = "ios_press_alpha"
    )

    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            alpha = alphaState.value
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                waitForUpOrCancellation()
                isPressed = false
            }
        }
}

/**
 * Full-edge / interactive swipe-back gesture that follows the finger in real-time,
 * with velocity-based settle, parallax dimming, and Android Predictive Back support.
 */
fun Modifier.iosSwipeBack(
    enabled: Boolean = true,
    edgeWidth: Dp = 56.dp,
    onBack: () -> Unit
): Modifier = composed {
    if (!enabled) return@composed this

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val edgeThresholdPx = with(density) { edgeWidth.toPx() }
    val offsetX = remember { Animatable(0f) }
    var screenWidthPx by remember { mutableFloatStateOf(1080f) }
    var isTrackingDrag by remember { mutableStateOf(false) }

    // Predictive back handler integration safely guarded
    val backDispatcherOwner = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current
    if (enabled && backDispatcherOwner != null) {
        PredictiveBackHandler(enabled = enabled) { progress: Flow<BackEventCompat> ->
            val safeWidth = screenWidthPx.coerceAtLeast(1f)
            try {
                progress.collect { backEvent ->
                    val targetProgress = backEvent.progress
                    val simulatedOffset = safeWidth * 0.35f * targetProgress
                    offsetX.snapTo(simulatedOffset)
                }
                // User completed the back gesture
                offsetX.animateTo(
                    targetValue = safeWidth,
                    animationSpec = Motion.DefaultFloat
                )
                onBack()
            } catch (_: CancellationException) {
                // User cancelled back gesture
                offsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = Motion.DefaultFloat
                )
            }
        }
    }

    this
        .onSizeChanged { size ->
            if (size.width > 0) {
                screenWidthPx = size.width.toFloat()
            }
        }
        .graphicsLayer {
            translationX = offsetX.value
        }
        .drawWithContent {
            val currentOffset = offsetX.value
            drawContent()
            if (currentOffset > 0f) {
                // Subtle scrim dim behind the moving page
                val safeWidth = screenWidthPx.coerceAtLeast(1f)
                val alpha = ((1f - (currentOffset / safeWidth)) * 0.35f).coerceIn(0f, 0.35f)
                drawRect(color = Color.Black.copy(alpha = alpha))
            }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val velocityTracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                    velocityTracker.resetTracking()
                    isTrackingDrag = startOffset.x <= edgeThresholdPx
                },
                onDragEnd = {
                    if (!isTrackingDrag) return@detectHorizontalDragGestures
                    isTrackingDrag = false
                    val velocity = velocityTracker.calculateVelocity().x
                    val current = offsetX.value
                    val safeWidth = screenWidthPx.coerceAtLeast(1f)
                    val shouldDismiss = current > safeWidth * 0.32f || velocity > 1200f
                    scope.launch {
                        if (shouldDismiss) {
                            offsetX.animateTo(
                                targetValue = safeWidth,
                                initialVelocity = velocity.coerceAtLeast(0f),
                                animationSpec = Motion.DefaultFloat
                            )
                            onBack()
                        } else {
                            offsetX.animateTo(
                                targetValue = 0f,
                                initialVelocity = velocity,
                                animationSpec = Motion.DefaultFloat
                            )
                        }
                    }
                },
                onDragCancel = {
                    isTrackingDrag = false
                    scope.launch {
                        offsetX.animateTo(0f, animationSpec = Motion.DefaultFloat)
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (!isTrackingDrag && change.position.x - dragAmount <= edgeThresholdPx) {
                        isTrackingDrag = true
                    }
                    if (isTrackingDrag) {
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val newOffset = (offsetX.value + dragAmount).coerceAtLeast(0f)
                        scope.launch {
                            offsetX.snapTo(newOffset)
                        }
                    }
                }
            )
        }
}

/**
 * Staggered fade-and-slide-up entrance for list items on first load.
 * Caps stagger delay to initial visible items (index <= 7) so fast scrolling stays razor-sharp.
 * Bypasses translation when accessibility Reduce Motion is active.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    baseDelayMs: Int = 24
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) return@composed this

    val isInitialViewport = index <= 7
    val alpha = remember { Animatable(if (isInitialViewport) 0f else 0.72f) }
    val offsetY = remember { Animatable(if (isInitialViewport) 20f else 8f) }

    LaunchedEffect(Unit) {
        if (isInitialViewport) {
            val delayTime = (index * baseDelayMs).toLong()
            if (delayTime > 0L) kotlinx.coroutines.delay(delayTime)
        }
        launch {
            alpha.animateTo(1f, animationSpec = Motion.fastTween())
        }
        launch {
            offsetY.animateTo(0f, animationSpec = Motion.defaultSpring())
        }
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        this.translationY = offsetY.value
    }
}

/**
 * Smooth vertical fading edges so scrolling content glides cleanly beneath floating glass headers and bottom bars.
 */
fun Modifier.verticalFadingEdge(
    topFadeHeight: Dp = 14.dp,
    bottomFadeHeight: Dp = 22.dp
): Modifier = this
    .graphicsLayer {
        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
    }
    .drawWithContent {
        drawContent()
        val topPx = topFadeHeight.toPx().coerceAtLeast(0f)
        val bottomPx = bottomFadeHeight.toPx().coerceAtLeast(0f)
        val h = size.height
        if (h <= 0f) return@drawWithContent
        if (topPx > 0f && topPx < h * 0.45f) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx
                ),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
            )
        }
        if (bottomPx > 0f && bottomPx < h * 0.45f) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = h - bottomPx,
                    endY = h
                ),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
            )
        }
    }

/**
 * Gentle cinematic breathing scale animation for hero icons, call avatars, and empty states.
 */
fun Modifier.cinematicBreathing(
    enabled: Boolean = true,
    minScale: Float = 0.97f,
    maxScale: Float = 1.03f,
    durationMs: Int = 2600
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (!enabled || reduceMotion) return@composed this
    val transition = rememberInfiniteTransition(label = "cinematic_breathing")
    val scale = transition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = Motion.SoftInOutEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_scale"
    )
    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Shared Transition Scopes for cross-screen avatar and chat title transitions.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope: ProvidableCompositionLocal<SharedTransitionScope?> =
    compositionLocalOf { null }

val LocalNavAnimatedVisibilityScope: ProvidableCompositionLocal<AnimatedVisibilityScope?> =
    compositionLocalOf { null }

/**
 * Shared element modifier for chat avatar transitions between list and conversation header.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedChatAvatar(conversationId: String): Modifier = composed {
    if (conversationId.isBlank()) return@composed this
    val sharedScope = LocalSharedTransitionScope.current
    val animScope = LocalNavAnimatedVisibilityScope.current
    val reduceMotion = LocalReduceMotion.current
    if (!reduceMotion && sharedScope != null && animScope != null) {
        with(sharedScope) {
            this@composed.sharedElement(
                state = rememberSharedContentState(key = "conv_avatar_$conversationId"),
                animatedVisibilityScope = animScope,
                boundsTransform = { _, _ -> Motion.defaultSpring() }
            )
        }
    } else {
        this
    }
}

/**
 * Shared bounds modifier for chat name/title transitions.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedChatTitle(conversationId: String): Modifier = composed {
    if (conversationId.isBlank()) return@composed this
    val sharedScope = LocalSharedTransitionScope.current
    val animScope = LocalNavAnimatedVisibilityScope.current
    val reduceMotion = LocalReduceMotion.current
    if (!reduceMotion && sharedScope != null && animScope != null) {
        with(sharedScope) {
            this@composed.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "conv_title_$conversationId"),
                animatedVisibilityScope = animScope,
                boundsTransform = { _, _ -> Motion.defaultSpring() }
            )
        }
    } else {
        this
    }
}

/**
 * Universal Haptics interface respecting system accessibility preferences.
 */
class MotionHaptics(private val view: View) {
    /** Light haptic on tab switch, toggles, send, reactions. */
    fun light() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }

    /** Subtle selection tick for segmented controls and sliders. */
    fun selection() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    /** Medium tactile haptic for long-press and gestures. */
    fun medium() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Success affirmative pulse upon verification or completion. */
    fun success() {
        val code = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> HapticFeedbackConstants.CONTEXT_CLICK
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }

    /** Soft error haptic when input is invalid or action fails. */
    fun error() {
        val code = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.REJECT
            else -> HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

@Composable
fun rememberMotionHaptics(): MotionHaptics {
    val view = LocalView.current
    return remember(view) { MotionHaptics(view) }
}
