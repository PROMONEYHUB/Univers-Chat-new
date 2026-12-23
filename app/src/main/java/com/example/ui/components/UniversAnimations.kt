package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Dimens
import com.example.ui.theme.LocalIsTelegramDark

/**
 * Consistent 200-250ms motion specs across tabs, pushes, and lists.
 */
object UniversMotion {
    val FluidOutEasing = Motion.FluidOutEasing
    val SoftInOutEasing = Motion.SoftInOutEasing

    val SnappyFloatSpring = Motion.SnappyFloat
    val GentleFloatSpring = Motion.DefaultFloat
    val ListPlacementSpring = Motion.DefaultIntOffset

    const val PUSH_ENTER_MS = 220
    const val PUSH_EXIT_MS = 200
    const val TAB_SWITCH_MS = 200
}

fun Modifier.bouncyPressScale(
    pressedScale: Float = 0.97f
): Modifier = this.iosPressEffect(pressedScale = pressedScale, pressedAlpha = 0.94f)

@Composable
fun rememberCosmicAuraHeaderBrush(isDark: Boolean): Brush {
    val bg = MaterialTheme.colorScheme.background
    return remember(isDark, bg) { SolidColor(bg) }
}

@Composable
fun UniversOrbitLoader(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    @Suppress("UNUSED_PARAMETER") secondaryColor: Color = MaterialTheme.colorScheme.primary
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = primaryColor,
        strokeWidth = 2.2.dp
    )
}

@Composable
fun UniversAnimatedSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier
) {
    LaunchedEffect(visible) {
        if (visible) onFinished()
    }
}

@Composable
private fun rememberUniversShimmerAlpha(): State<Float> {
    val transition = rememberInfiniteTransition(label = "univers_shimmer")
    return transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = UniversMotion.SoftInOutEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "univers_shimmer_alpha"
    )
}

private fun Modifier.universShimmerBackground(
    alphaState: State<Float>,
    isDark: Boolean
): Modifier {
    val baseColor = if (isDark) Color(0xFF212123) else Color(0xFFEBE6DE)
    return this
        .graphicsLayer { alpha = alphaState.value }
        .background(baseColor)
}

@Composable
fun rememberUniversShimmerBrush(): Brush {
    val isDark = LocalIsTelegramDark.current
    val baseColor = if (isDark) Color(0xFF212123) else Color(0xFFEBE6DE)
    return remember(isDark) { SolidColor(baseColor) }
}

@Composable
fun UniversChatsSkeletonLoading(
    modifier: Modifier = Modifier
) {
    val shimmerProgress = rememberUniversShimmerAlpha()
    val isDark = LocalIsTelegramDark.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        items(8, key = { "skeleton_row_$it" }, contentType = { "skeleton_row" }) { idx ->
            val titleFrac = listOf(0.46f, 0.58f, 0.38f, 0.62f, 0.42f, 0.52f, 0.40f, 0.55f)[idx % 8]
            val subFrac = listOf(0.84f, 0.72f, 0.90f, 0.66f, 0.78f, 0.85f, 0.68f, 0.76f)[idx % 8]
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.ChatRowHeight)
                        .padding(horizontal = Dimens.Space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.AvatarListSize)
                            .clip(CircleShape)
                            .universShimmerBackground(shimmerProgress, isDark)
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space1_5))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(titleFrac)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .universShimmerBackground(shimmerProgress, isDark)
                            )
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .universShimmerBackground(shimmerProgress, isDark)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(subFrac)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .universShimmerBackground(shimmerProgress, isDark)
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 80.dp, end = Dimens.Space2),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
fun UniversChatRoomSkeletonLoading(
    modifier: Modifier = Modifier
) {
    val shimmerProgress = rememberUniversShimmerAlpha()
    val isDark = LocalIsTelegramDark.current
    val bubbleSpecs = remember {
        listOf(
            Pair(false, 0.64f),
            Pair(true, 0.50f),
            Pair(false, 0.74f),
            Pair(false, 0.44f),
            Pair(true, 0.68f),
            Pair(true, 0.40f)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.Space2, vertical = Dimens.Space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1_5)
    ) {
        bubbleSpecs.forEach { (isOwn, widthFrac) ->
            val shape = RoundedCornerShape(
                topStart = Dimens.BubbleRadius,
                topEnd = Dimens.BubbleRadius,
                bottomStart = if (isOwn) Dimens.BubbleRadius else Dimens.BubbleTailCornerRadius,
                bottomEnd = if (isOwn) Dimens.BubbleTailCornerRadius else Dimens.BubbleRadius
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(widthFrac)
                        .height(48.dp)
                        .clip(shape)
                        .universShimmerBackground(shimmerProgress, isDark)
                )
            }
        }
    }
}

@Composable
fun UniversPeopleSkeletonLoading(
    modifier: Modifier = Modifier
) {
    val shimmerProgress = rememberUniversShimmerAlpha()
    val isDark = LocalIsTelegramDark.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(7, key = { "skeleton_person_$it" }, contentType = { "skeleton_person" }) { idx ->
            val nameFrac = listOf(0.50f, 0.62f, 0.44f, 0.56f, 0.40f, 0.60f, 0.48f)[idx % 7]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.ChatRowHeight)
                    .padding(horizontal = Dimens.Space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.AvatarListSize)
                        .clip(CircleShape)
                        .universShimmerBackground(shimmerProgress, isDark)
                )
                Spacer(modifier = Modifier.width(Dimens.Space1_5))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(nameFrac)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .universShimmerBackground(shimmerProgress, isDark)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.36f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .universShimmerBackground(shimmerProgress, isDark)
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp, end = Dimens.Space2),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}
