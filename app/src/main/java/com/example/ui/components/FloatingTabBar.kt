package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.roundToInt

@Immutable
data class FloatingTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Long = 0L,
    val testTag: String
)

/**
 * Floating pill bottom navigation bar with crisp 1.dp architectural border,
 * sliding emerald active capsule, and subtle ambient mint glow under the active tab.
 */
@Composable
fun FloatingTabBar(
    items: List<FloatingTabItem>,
    selectedRoute: String?,
    onSelectRoute: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onNewMessageClick: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") reduceEffectsEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reduceMotion = useReduceMotion()
    val density = LocalDensity.current

    val selectedIndex = remember(items, selectedRoute) {
        items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    }

    val pillShape = RoundedCornerShape(32.dp)
    val surfaceBrush = when {
        tokens.isOled -> Brush.verticalGradient(
            listOf(Color(0xFF000000), Color(0xFF000000))
        )
        tokens.isDark -> Brush.verticalGradient(
            listOf(
                Color(0xF0141414),
                Color(0xF7080808)
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                Color(0xFCFFFFFF),
                Color(0xF5F2F2F2)
            )
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .height(66.dp)
                .shadow(
                    elevation = when {
                        tokens.isOled -> 0.dp
                        tokens.isDark -> 18.dp
                        else -> 14.dp
                    },
                    shape = pillShape,
                    ambientColor = tokens.shadowColor,
                    spotColor = tokens.accentBlue.copy(
                        alpha = when {
                            tokens.isOled -> 0f
                            tokens.isDark -> 0.24f
                            else -> 0.16f
                        }
                    )
                )
                .clip(pillShape)
                .background(surfaceBrush)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            tokens.borderBrightTopLeft.copy(alpha = if (tokens.isDark) 0.36f else 0.30f),
                            tokens.borderArchitectural
                        )
                    ),
                    shape = pillShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val tabCount = items.size.coerceAtLeast(1)
            val tabWidthDp = maxWidth / tabCount
            val tabWidthPx = with(density) { tabWidthDp.toPx() }
            val capsuleShape = RoundedCornerShape(26.dp)

            val animatedIndex = animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = if (reduceMotion) Motion.fadeTween() else spring(
                    dampingRatio = 0.78f,
                    stiffness = 380f
                ),
                label = "floating_pill_tab_index"
            )

            // Sleek monochrome active capsule with crisp hairline rim (no foggy white wash)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset((animatedIndex.value * tabWidthPx).roundToInt(), 0)
                    }
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(capsuleShape)
                    .background(
                        if (tokens.isDark) {
                            Color.White.copy(alpha = if (tokens.isOled) 0.12f else 0.10f)
                        } else {
                            Color.Black.copy(alpha = 0.07f)
                        }
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (tokens.isDark) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            Color.Black.copy(alpha = 0.09f)
                        },
                        shape = capsuleShape
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    FloatingPillTabButton(
                        item = item,
                        selected = isSelected,
                        activeAccent = tokens.accentBlue,
                        inactiveColor = tokens.textSecondary,
                        reduceMotion = reduceMotion,
                        onClick = {
                            if (item.route != selectedRoute) {
                                haptics.tick()
                            }
                            onSelectRoute(item.route)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingPillTabButton(
    item: FloatingTabItem,
    selected: Boolean,
    activeAccent: Color,
    inactiveColor: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "tab_press_scale"
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) activeAccent else inactiveColor,
        animationSpec = tween(durationMillis = 160),
        label = "tab_content_color"
    )

    val badgeScale = remember { Animatable(1f) }
    val previousBadge = remember { mutableLongStateOf(item.badgeCount) }
    LaunchedEffect(item.badgeCount, reduceMotion) {
        if (item.badgeCount > 0L && item.badgeCount != previousBadge.longValue && !reduceMotion) {
            badgeScale.snapTo(0.76f)
            badgeScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f))
        }
        previousBadge.longValue = item.badgeCount
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .testTag(item.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp)
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
            if (item.badgeCount > 0L) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 9.dp, y = (-4).dp)
                        .graphicsLayer {
                            scaleX = badgeScale.value
                            scaleY = badgeScale.value
                        }
                        .defaultMinSize(minWidth = 18.dp, minHeight = 16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(tokens.accentBlue, tokens.outgoingBubbleBottom)
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = tokens.canvasBase,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = if (item.badgeCount > 99L) "99+" else item.badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = tokens.onAccent,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
