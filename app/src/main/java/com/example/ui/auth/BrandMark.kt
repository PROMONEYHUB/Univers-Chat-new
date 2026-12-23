package com.example.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
 * Renders the bespoke Univers Chat hero logo (res/drawable/img_hero_logo.png).
 * Supports:
 * - 700ms vertical reveal & scale settle on Hero (once per launch, skipped when Reduce Motion is active)
 * - Slow 6dp 4s vertical idle float on Hero
 * - Crisp 32dp render for Phone / Code / Profile top bar shared element transitions
 */
@Composable
fun BrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
    animateDrawIntro: Boolean = false,
    enableIdleFloat: Boolean = false,
    drawProgressOverride: Float? = null,
    contentDescription: String? = null
) {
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
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
            AuthLaunchState.heroIntroCompleted = true
        }
    }

    val effectiveProgress = (drawProgressOverride ?: drawProgress.value).coerceIn(0f, 1f)

    val floatOffsetDp = if (enableIdleFloat && !reduceMotion && !isPreview && effectiveProgress >= 0.99f) {
        val infinite = rememberInfiniteTransition(label = "brand_mark_idle_float")
        val y by infinite.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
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
            .graphicsLayer {
                translationY = floatOffsetDp.dp.toPx()
                val scale = 0.92f + (0.08f * effectiveProgress)
                scaleX = scale
                scaleY = scale
                alpha = (0.15f + 0.85f * effectiveProgress).coerceIn(0f, 1f)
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
        Image(
            painter = painterResource(id = R.drawable.img_hero_logo),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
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
