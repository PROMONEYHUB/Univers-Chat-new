package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens

@Immutable
data class SegmentedTabItem<T>(
    val value: T,
    val label: String,
    val badgeCount: Int = 0,
    val testTag: String? = null
)

/**
 * Native iOS UISegmentedControl-style sliding glass pill selector without expensive blur passes.
 */
@Composable
fun <T> IosSegmentedControl(
    items: List<SegmentedTabItem<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val selectedIndex = items.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val trackBg = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> Color(0xFF141414)
        else -> Color(0xFFF2F2F2)
    }
    val thumbBg = when {
        tokens.isOled -> Color(0xFF1F1F1F)
        tokens.isDark -> Color(0xFF262626)
        else -> Color.White
    }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .border(width = 1.dp, color = tokens.borderArchitectural, shape = RoundedCornerShape(14.dp))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            val segmentWidth = maxWidth / items.size
            val segmentWidthPx = with(density) { segmentWidth.toPx() }
            val thumbTranslationPx by animateFloatAsState(
                targetValue = segmentWidthPx * selectedIndex,
                animationSpec = tween(durationMillis = 210, easing = Motion.FluidOutEasing),
                label = "ios_segment_thumb"
            )

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = thumbTranslationPx
                    }
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(11.dp))
                    .background(thumbBg)
                    .border(
                        width = 1.dp,
                        color = tokens.borderArchitectural,
                        shape = RoundedCornerShape(11.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val isSelected = item.value == selectedValue
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(9.5.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isSelected) {
                                    haptics.selectionTick()
                                    onSelect(item.value)
                                }
                            }
                            .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.badgeCount > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(tokens.accentBlue)
                                        .padding(horizontal = 5.dp, vertical = 0.5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.onAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
