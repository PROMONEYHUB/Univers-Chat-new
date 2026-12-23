package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = tokens.textSecondary,
        modifier = Modifier.padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
internal fun SettingsRowDivider() {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    HorizontalDivider(
        thickness = 0.55.dp,
        color = tokens.borderMid,
        modifier = Modifier.padding(start = 54.dp, end = 16.dp)
    )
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
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = tokens.textSecondary,
                modifier = Modifier.padding(end = if (showChevron || !trailingBadge.isNullOrBlank()) 8.dp else 0.dp)
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = tokens.accentBlue.copy(alpha = 0.24f)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(20.dp)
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
            .defaultMinSize(minHeight = 56.dp)
            .clickable {
                haptics.selectionTick()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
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
                checkedThumbColor = Color.White,
                checkedTrackColor = tokens.accentBlue,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = if (tokens.isDark) Color(0xFF28282A) else Color(0xFFE6E0D7),
                uncheckedBorderColor = tokens.borderMid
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
    val trackColor = if (tokens.isDark) Color(0xFF212123) else Color(0xFFF1EDE7)
    val thumbColor = if (tokens.isDark) Color(0xFF2E2E31) else Color.White

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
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
    val incomingBg = if (tokens.isDark) Color(0xFF212123) else Color.White
    val outgoingBg = tokens.accentBlue
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (tokens.isDark) Color(0xFF0E0E0F) else Color(0xFFF1EDE7))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                .background(incomingBg)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Hey! How does this text size feel?",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.End)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 4.dp))
                .background(outgoingBg)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Crisp and super smooth.",
                style = MaterialTheme.typography.bodyMedium,
                color = com.example.ui.theme.LocalGlassTokens.current.onAccent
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
            com.example.ui.theme.UniversAccentTheme.CORAL to "Coral",
            com.example.ui.theme.UniversAccentTheme.AMBER to "Amber",
            com.example.ui.theme.UniversAccentTheme.SAGE to "Sage",
            com.example.ui.theme.UniversAccentTheme.ROSE to "Rose",
            com.example.ui.theme.UniversAccentTheme.INK to "Ink"
        )
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (theme, label) ->
            val selected = theme.name.equals(selectedKey, ignoreCase = true)
            val swatchColor = theme.primary(isDark)
            val iconColor = theme.onPrimary(isDark)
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
