package com.example.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Animated deep liquid mesh gradient backdrop for glass surfaces to blur.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier
) {
    LiquidGlassMeshBackground(modifier = modifier)
}

@Composable
fun rememberGlassRimBrush(
    highlighted: Boolean = false
): Brush = GlassmorphismDefaults.rememberBorderBrush(highlighted = highlighted)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    highlighted: Boolean = false,
    tintAlpha: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = shape,
        highlighted = highlighted,
        tintAlpha = tintAlpha,
        content = content
    )
}

@Composable
fun GlassIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = Color.White,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
        blurRadius = 14.dp,
        tintColor = if (containerColor == MaterialTheme.colorScheme.surfaceVariant) null else containerColor,
        shadowElevation = 2.dp,
        enableBlur = false,
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
