package com.example.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LocalReduceMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TelegramDarkCardSurface

/**
 * Ensures the Hero intro sequence runs only once per app launch.
 */
object AuthLaunchState {
    @Volatile
    var heroIntroCompleted: Boolean = false
}

/**
 * Renders the crisp monochrome Bubble Chat interlocking speech-bubble vector mark.
 * Adapts seamlessly to Light (#111111), Dark (#FFFFFF), and OLED (#FFFFFF) surfaces
 * with zero background box or color tint.
 */
@Composable
fun BrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
    animateDrawIntro: Boolean = false,
    enableIdleFloat: Boolean = false,
    drawProgressOverride: Float? = null,
    tintOverride: Color? = null,
    contentDescription: String? = null
) {
    val tokens = LocalGlassTokens.current
    val fgColor = tintOverride ?: tokens.textPrimary
    val isPreview = LocalInspectionMode.current
    val reduceMotion = LocalReduceMotion.current

    val shouldAnimateDraw = animateDrawIntro && !reduceMotion && !isPreview && !AuthLaunchState.heroIntroCompleted
    val drawProgress = remember(shouldAnimateDraw) {
        Animatable(if (shouldAnimateDraw) 0f else 1f)
    }

    LaunchedEffect(shouldAnimateDraw) {
        if (shouldAnimateDraw) {
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
            AuthLaunchState.heroIntroCompleted = true
        }
    }

    val effectiveProgress = (drawProgressOverride ?: drawProgress.value).coerceIn(0f, 1f)

    val floatOffsetDp = if (enableIdleFloat && !reduceMotion && !isPreview && effectiveProgress >= 0.99f) {
        val infinite = rememberInfiniteTransition(label = "brand_mark_idle_float")
        val y by infinite.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "brand_mark_float_y"
        )
        y
    } else {
        0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(
                if (!contentDescription.isNullOrBlank()) {
                    Modifier.semantics {
                        semanticsContentDescription = contentDescription
                    }
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                translationY = floatOffsetDp.dp.toPx()
                val scale = 0.90f + (0.10f * effectiveProgress)
                scaleX = scale
                scaleY = scale
                alpha = (0.20f + 0.80f * effectiveProgress).coerceIn(0f, 1f)
            }
            .drawWithContent {
                if (effectiveProgress < 0.999f) {
                    clipRect(bottom = this.size.height * effectiveProgress) {
                        this@drawWithContent.drawContent()
                    }
                } else {
                    drawContent()
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = (w * 0.065f).coerceAtLeast(1.6f)

            // Back secondary bubble (top-right, clean monochrome outline)
            val backW = w * 0.56f
            val backH = h * 0.44f
            val backLeft = w * 0.36f
            val backTop = h * 0.14f
            drawRoundRect(
                color = fgColor.copy(alpha = 0.42f),
                topLeft = Offset(backLeft, backTop),
                size = Size(backW, backH),
                cornerRadius = CornerRadius(backH * 0.46f, backH * 0.46f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Back bubble subtle right tail
            val backTail = Path().apply {
                moveTo(backLeft + backW * 0.72f, backTop + backH - strokeW * 0.3f)
                lineTo(backLeft + backW * 0.88f, backTop + backH + h * 0.085f)
                lineTo(backLeft + backW * 0.54f, backTop + backH - strokeW * 0.3f)
            }
            drawPath(
                path = backTail,
                color = fgColor.copy(alpha = 0.42f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Clear halo around front bubble so the overlap reads cleanly on every background
            val frontW = w * 0.64f
            val frontH = h * 0.50f
            val frontLeft = w * 0.08f
            val frontTop = h * 0.30f
            val haloPad = strokeW * 0.9f
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(frontLeft - haloPad, frontTop - haloPad),
                size = Size(frontW + haloPad * 2f, frontH + haloPad * 2f),
                cornerRadius = CornerRadius((frontH + haloPad * 2f) * 0.46f, (frontH + haloPad * 2f) * 0.46f),
                blendMode = BlendMode.Clear
            )

            // Front primary bubble (bottom-left, solid high-contrast monochrome)
            drawRoundRect(
                color = fgColor,
                topLeft = Offset(frontLeft, frontTop),
                size = Size(frontW, frontH),
                cornerRadius = CornerRadius(frontH * 0.46f, frontH * 0.46f)
            )
            val frontTail = Path().apply {
                moveTo(frontLeft + frontW * 0.16f, frontTop + frontH * 0.82f)
                lineTo(frontLeft + frontW * 0.04f, frontTop + frontH + h * 0.11f)
                lineTo(frontLeft + frontW * 0.40f, frontTop + frontH * 0.88f)
                close()
            }
            drawPath(path = frontTail, color = fgColor)

            // Three crisp transparent dots punched through the front bubble
            val dotRadius = (w * 0.042f).coerceAtLeast(1.2f)
            val dotY = frontTop + frontH * 0.50f
            val dotCenterX = frontLeft + frontW * 0.50f
            val dotSpacing = frontW * 0.22f
            for (i in -1..1) {
                drawCircle(
                    color = Color.Transparent,
                    radius = dotRadius,
                    center = Offset(dotCenterX + i * dotSpacing, dotY),
                    blendMode = BlendMode.Clear
                )
            }
        }
    }
}

/**
 * Shared top bar for Phone, Code, and Profile Setup steps:
 * top-left 48dp Back button + centered 32dp brand mark.
 */
@Composable
fun AuthStepTopBar(
    onBack: () -> Unit,
    backEnabled: Boolean = true,
    backContentDescription: String = "Back",
    brandMarkModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            enabled = backEnabled,
            modifier = Modifier
                .size(48.dp)
                .testTag("auth_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = backContentDescription,
                tint = tokens.textPrimary
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            BrandMark(
                size = 32.dp,
                modifier = brandMarkModifier
            )
        }

        // Balance the 48dp leading back icon so brand mark stays centered
        Spacer(modifier = Modifier.size(48.dp))
    }
}

enum class LegalDocumentType {
    TERMS,
    PRIVACY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthLegalSheet(
    documentType: LegalDocumentType,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val title = if (documentType == LegalDocumentType.TERMS) {
        "Terms of Service"
    } else {
        "Privacy Policy"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (tokens.isDark) TelegramDarkCardSurface else Color.White,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(14.dp))

            if (documentType == LegalDocumentType.TERMS) {
                LegalParagraph(
                    heading = "1. Your Account",
                    body = "You verify your account with your phone number via a 6-digit WhatsApp code. Keep your device and WhatsApp account secure, and choose a username that does not impersonate others or violate applicable laws."
                )
                LegalParagraph(
                    heading = "2. Acceptable Use",
                    body = "Do not use Bubble Chat to send spam, malware, automated bulk messages, or illegal content. Accounts reported for abuse may be restricted."
                )
                LegalParagraph(
                    heading = "3. Calls & Messaging",
                    body = "Voice calls, video calls, and messages depend on your internet connection and recipient availability. Emergency calling (such as 911 or 112) is not supported."
                )
            } else {
                LegalParagraph(
                    heading = "1. Phone Number & Verification",
                    body = "Your phone number is used solely to deliver one-time verification codes via WhatsApp and authenticate your Firebase account."
                )
                LegalParagraph(
                    heading = "2. Messages & Encryption",
                    body = "Your profile, display name, username, and chats are stored securely in Firebase. Voice and video calls connect directly where possible via WebRTC."
                )
                LegalParagraph(
                    heading = "3. Contacts & Controls",
                    body = "Contact syncing is optional. When enabled, phone numbers are hashed with HMAC-SHA256 before matching and can be deleted at any time in Settings > Privacy."
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        color = tokens.accentBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalParagraph(
    heading: String,
    body: String
) {
    val tokens = LocalGlassTokens.current
    Text(
        text = heading,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = tokens.textPrimary
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = tokens.textSecondary,
        lineHeight = 21.sp
    )
    Spacer(modifier = Modifier.height(16.dp))
}
