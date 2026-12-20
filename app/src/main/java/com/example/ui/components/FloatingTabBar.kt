package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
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
 * Floating translucent capsule tab bar with a sliding accent pill,
 * icon squash on selection, popping unread badges, soft bottom fade gradient,
 * and a detached 62dp circular "New message" button on the right.
 */
@Composable
fun FloatingTabBar(
    items: List<FloatingTabItem>,
    selectedRoute: String?,
    onSelectRoute: (String) -> Unit,
    onNewMessageClick: () -> Unit,
    reduceEffectsEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reduceMotion = useReduceMotion()
    val density = LocalDensity.current

    val selectedIndex = remember(items, selectedRoute) {
        items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    }

    val fadeBaseColor = tokens.canvasBase
    val capsuleFillTop = if (tokens.isDark) {
        if (reduceEffectsEnabled) Color(0xF5151C28) else Color(0xEC1B2434)
    } else {
        if (reduceEffectsEnabled) Color(0xF8FFFFFF) else Color(0xF2FFFFFF)
    }
    val capsuleFillBottom = if (tokens.isDark) {
        if (reduceEffectsEnabled) Color(0xF5121822) else Color(0xE8131A26)
    } else {
        if (reduceEffectsEnabled) Color(0xF8F7F9FC) else Color(0xEDF4F7FB)
    }
    val edgeColor = if (tokens.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    val activeAccent = if (tokens.isDark) tokens.accentCyan else tokens.accentBlue
    val pillColor = activeAccent.copy(alpha = if (tokens.isDark) 0.18f else 0.14f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val gradientHeight = 100.dp.toPx()
                val startY = (size.height - gradientHeight).coerceAtLeast(0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, fadeBaseColor.copy(alpha = 0.92f), fadeBaseColor),
                        startY = startY,
                        endY = size.height
                    )
                )
            }
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp, top = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Capsule Tab Bar (max 340dp wide, 62dp tall, 4dp inner padding)
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .height(62.dp)
                    .shadow(
                        elevation = if (tokens.isDark) 14.dp else 12.dp,
                        shape = CircleShape,
                        ambientColor = tokens.shadowColor,
                        spotColor = tokens.shadowColor
                    )
                    .clip(CircleShape)
            ) {
                // Layered frosted-style vertical sheen (sharp, fast, zero flat self-blur artifacts)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            brush = Brush.verticalGradient(listOf(capsuleFillTop, capsuleFillBottom)),
                            shape = CircleShape
                        )
                )

                // Specular top inner highlight rim
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    edgeColor,
                                    edgeColor.copy(alpha = if (tokens.isDark) 0.06f else 0.04f)
                                )
                            ),
                            shape = CircleShape
                        )
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    val tabCount = items.size.coerceAtLeast(1)
                    val tabWidthPx = with(density) { (maxWidth / tabCount).toPx() }
                    val tabWidthDp = maxWidth / tabCount

                    val animatedIndex = animateFloatAsState(
                        targetValue = selectedIndex.toFloat(),
                        animationSpec = if (reduceMotion) Motion.fadeTween() else Motion.Pill,
                        label = "floating_tab_pill_index"
                    )

                    // Sliding selection pill
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset((animatedIndex.value * tabWidthPx).roundToInt(), 0)
                            }
                            .width(tabWidthDp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(pillColor)
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = index == selectedIndex
                            FloatingTabButton(
                                item = item,
                                selected = isSelected,
                                activeAccent = activeAccent,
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

            Spacer(modifier = Modifier.width(10.dp))

            // Separate 62dp circular "New message" button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(62.dp)
                    .pressScale(targetScale = 0.90f)
                    .shadow(
                        elevation = if (tokens.isDark) 12.dp else 10.dp,
                        shape = CircleShape,
                        ambientColor = tokens.accentBlue.copy(alpha = 0.45f),
                        spotColor = tokens.accentBlue.copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onNewMessageClick()
                        }
                    )
                    .testTag("floating_new_message_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "New message",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingTabButton(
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

    val contentColor by animateColorAsState(
        targetValue = if (selected) activeAccent else inactiveColor,
        animationSpec = Motion.fadeTween(),
        label = "floating_tab_color"
    )

    // Selected icon squash: 1 -> 0.82 (120ms) -> 1 (Release spring)
    val iconScale = remember { Animatable(1f) }
    LaunchedEffect(selected, reduceMotion) {
        if (selected && !reduceMotion) {
            iconScale.animateTo(0.82f, animationSpec = tween(durationMillis = Motion.DURATION_FADE))
            iconScale.animateTo(1f, animationSpec = Motion.Release)
        } else {
            iconScale.snapTo(1f)
        }
    }

    // Badge pop when count changes: 1 -> 1.25 -> 1
    val badgeScale = remember { Animatable(1f) }
    val previousBadge = remember { androidx.compose.runtime.mutableLongStateOf(item.badgeCount) }
    LaunchedEffect(item.badgeCount, reduceMotion) {
        if (item.badgeCount > 0L && item.badgeCount != previousBadge.longValue && !reduceMotion) {
            badgeScale.snapTo(1f)
            badgeScale.animateTo(1.25f, animationSpec = tween(durationMillis = 100))
            badgeScale.animateTo(1f, animationSpec = Motion.Pop)
        }
        previousBadge.longValue = item.badgeCount
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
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
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        val s = iconScale.value
                        scaleX = s
                        scaleY = s
                    }
            )
            if (item.badgeCount > 0L) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 7.dp, y = (-4).dp)
                        .graphicsLayer {
                            val s = badgeScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(tokens.errorRed)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = if (item.badgeCount > 99L) "99+" else item.badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
