package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ln
import kotlin.math.pow

@Composable
internal fun SettingsSectionLabel(title: String) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = androidx.compose.ui.unit.TextUnit(0.8f, androidx.compose.ui.unit.TextUnitType.Sp)
        ),
        color = tokens.textSecondary,
        modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
    )
}

@Composable
internal fun SettingsCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    val cardSurface = if (tokens.isOled) {
        Color(0xFF0A0A0A)
    } else if (tokens.isDark) {
        tokens.surfaceElevated
    } else {
        Color(0xFFFFFFFF)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cardSurface)
            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp)),
        content = content
    )
}

@Composable
internal fun SettingsRowDivider() {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    HorizontalDivider(
        thickness = 1.dp,
        color = tokens.borderArchitectural,
        modifier = Modifier.padding(start = 62.dp, end = 14.dp)
    )
}

@Composable
private fun SettingsIconWell(icon: ImageVector, tint: Color? = null) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    val wellColor = if (tokens.isOled) {
        Color(0xFF161616)
    } else if (tokens.isDark) {
        Color(0xFF262626)
    } else {
        Color(0xFFF2F2F2)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(wellColor)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: tokens.textPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    trailingValue: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconWell(icon = icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingValue.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Medium,
                color = tokens.textSecondary,
                modifier = Modifier.padding(end = if (showChevron || !trailingBadge.isNullOrBlank()) 6.dp else 0.dp)
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = tokens.accentBlue
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = tokens.onAccent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textSecondary.copy(alpha = 0.72f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = com.example.ui.components.rememberIosHaptics()
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable {
                haptics.selectionTick()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconWell(icon = icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.selectionTick()
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accentBlue,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = when {
                    tokens.isOled -> Color(0xFF000000)
                    tokens.isDark -> Color(0xFF282828)
                    else -> Color(0xFFE6E6E6)
                },
                uncheckedBorderColor = tokens.borderArchitectural
            )
        )
    }
}

internal data class SegmentedOption<T>(
    val value: T,
    val label: String,
    val testTag: String
)

/**
 * Smooth iOS-style sliding-pill segmented control.
 * Respects LocalReduceMotion and LocalHapticsEnabled automatically.
 */
@Composable
internal fun <T> IosSegmentedControl(
    options: List<SegmentedOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    val haptics = com.example.ui.components.rememberIosHaptics()
    val reduceMotion = com.example.ui.components.LocalReduceMotion.current

    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val trackColor = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF1A1A1A)
        else -> Color(0xFFEEEEEE)
    }
    val thumbColor = when {
        tokens.isOled -> Color(0xFF141414)
        tokens.isDark -> Color(0xFF2B2B2B)
        else -> Color.White
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .then(
                if (tokens.isOled) {
                    Modifier.border(1.dp, tokens.borderArchitectural, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = if (reduceMotion) {
                tween(0)
            } else {
                spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            },
            label = "ios_segmented_thumb"
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = if (tokens.isDark) 0.dp else 1.5.dp,
                    shape = RoundedCornerShape(11.dp),
                    clip = false
                )
                .clip(RoundedCornerShape(11.dp))
                .background(thumbColor)
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) tokens.textPrimary else tokens.textSecondary,
                    animationSpec = tween(if (reduceMotion) 0 else 160),
                    label = "ios_segmented_text"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isSelected) {
                                haptics.selectionTick()
                                onSelect(option.value)
                            }
                        }
                        .testTag(option.testTag)
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun TextSizePreviewBubbles(
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    val incomingBg = tokens.incomingBubble
    val outgoingBrush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.canvasBase)
            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp))
                .background(incomingBg)
                .border(
                    width = 1.dp,
                    color = tokens.borderArchitectural,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
                )
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Hey! How does this look?",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.End)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp))
                .background(outgoingBrush)
                .border(
                    width = 1.dp,
                    color = if (tokens.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
                )
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Clean, balanced contrast.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onOutgoingBubble
            )
        }
    }
}

@Composable
internal fun AccentColorPickerRow(
    selectedKey: String,
    isDark: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    val options = remember {
        listOf(
            com.example.ui.theme.UniversAccentTheme.NOIR to "Noir",
            com.example.ui.theme.UniversAccentTheme.GRAPHITE to "Graphite",
            com.example.ui.theme.UniversAccentTheme.SLATE to "Slate",
            com.example.ui.theme.UniversAccentTheme.SILVER to "Ash",
            com.example.ui.theme.UniversAccentTheme.CHALK to "Chalk"
        )
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (theme, label) ->
            val selected = theme.name.equals(selectedKey, ignoreCase = true)
            val swatchColor = theme.outgoingTop(isDark)
            val iconColor = theme.onOutgoingBubble(isDark)
            val ringColor = if (selected) tokens.textPrimary else tokens.borderArchitectural
            val scale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (selected) 1.08f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "accent_swatch_scale_${theme.name}"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(theme.name) }
                    .testTag("accent_swatch_${theme.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(if (selected) 2.dp else 1.dp, ringColor, CircleShape)
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "$label selected",
                            tint = iconColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) tokens.textPrimary else tokens.textSecondary
                )
            }
        }
    }
}

internal object AppCacheHelper {
    suspend fun calculateCacheBytes(context: Context): Long = withContext(Dispatchers.IO) {
        runCatching {
            folderSize(context.cacheDir) + (context.externalCacheDir?.let(::folderSize) ?: 0L)
        }.getOrDefault(0L)
    }

    suspend fun clearCache(context: Context): Long = withContext(Dispatchers.IO) {
        runCatching {
            Coil.imageLoader(context).memoryCache?.clear()
        }
        runCatching {
            deleteChildren(context.cacheDir)
        }
        runCatching {
            context.externalCacheDir?.let(::deleteChildren)
        }
        calculateCacheBytes(context)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = 1024.0
        if (bytes < kb * kb) {
            val value = (bytes / kb).coerceAtLeast(0.1)
            return if (value < 10.0) String.format("%.1f KB", value) else String.format("%.0f KB", value)
        }
        val exp = (ln(bytes.toDouble()) / ln(kb)).toInt().coerceIn(2, 3)
        val unit = if (exp == 2) "MB" else "GB"
        return String.format("%.1f %s", bytes / kb.pow(exp.toDouble()), unit)
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf(::folderSize) ?: 0L
    }

    private fun deleteChildren(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching {
                if (child.isDirectory) child.deleteRecursively() else child.delete()
            }
        }
    }
}
