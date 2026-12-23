package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
 * Simple editorial 4-item bottom tab bar with a sliding accent indicator bar
 * and subtle spring feedback on press. Zero floating action buttons, zero glow.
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.canvasBase)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = tokens.borderMid
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp)
        ) {
            val tabCount = items.size.coerceAtLeast(1)
            val tabWidthDp = maxWidth / tabCount
            val tabWidthPx = with(density) { tabWidthDp.toPx() }
            val indicatorWidthDp = 28.dp
            val indicatorOffsetCenterPx = with(density) { ((tabWidthDp - indicatorWidthDp) / 2f).toPx() }

            val animatedIndex = animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = if (reduceMotion) Motion.fadeTween() else spring(
                    dampingRatio = 0.80f,
                    stiffness = 400f
                ),
                label = "bottom_tab_indicator_index"
            )

            // Crisp sliding accent indicator aligned to top edge
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (animatedIndex.value * tabWidthPx + indicatorOffsetCenterPx).roundToInt(),
                            0
                        )
                    }
                    .width(indicatorWidthDp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(tokens.accentBlue)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    EditorialTabButton(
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
private fun EditorialTabButton(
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

    // Subtle badge pop on increment
    val badgeScale = remember { Animatable(1f) }
    val previousBadge = remember { mutableLongStateOf(item.badgeCount) }
    LaunchedEffect(item.badgeCount, reduceMotion) {
        if (item.badgeCount > 0L && item.badgeCount != previousBadge.longValue && !reduceMotion) {
            badgeScale.snapTo(0.8f)
            badgeScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f))
        }
        previousBadge.longValue = item.badgeCount
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            if (item.badgeCount > 0L) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-3).dp)
                        .graphicsLayer {
                            scaleX = badgeScale.value
                            scaleY = badgeScale.value
                        }
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                        .clip(CircleShape)
                        .background(tokens.accentBlue)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = if (item.badgeCount > 99L) "99+" else item.badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp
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
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
