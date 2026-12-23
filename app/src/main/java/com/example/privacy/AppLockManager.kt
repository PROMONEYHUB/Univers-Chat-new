package com.example.privacy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.auth.BrandMark
import com.example.ui.components.BubbleAmbientField
import com.example.ui.components.BubbleUnlockModalOverlay
import com.example.ui.components.BubbleUnlockPhase
import com.example.ui.components.BubbleWaveTransitionOverlay
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TelegramDarkBackground
import com.example.ui.theme.TelegramDarkCardSurface
import com.example.ui.theme.UniversPrimary

enum class AppLockTimeout(
    val key: String,
    val label: String,
    val delayMs: Long
) {
    IMMEDIATE("immediate", "Immediately", 0L),
    ONE_MIN("1m", "After 1 minute", 60_000L),
    FIVE_MIN("5m", "After 5 minutes", 300_000L),
    FIFTEEN_MIN("15m", "After 15 minutes", 900_000L);

    companion object {
        fun fromKey(key: String?): AppLockTimeout =
            entries.firstOrNull { it.key == key } ?: IMMEDIATE
    }
}

/**
 * Pure decision helper for whether the app should lock when returning to foreground.
 */
fun shouldRelockApp(
    appLockEnabled: Boolean,
    isDeviceSecure: Boolean,
    lastBackgroundedAtMs: Long,
    nowMs: Long,
    timeout: AppLockTimeout
): Boolean {
    if (!appLockEnabled || !isDeviceSecure) return false
    if (lastBackgroundedAtMs <= 0L) return true
    val elapsed = (nowMs - lastBackgroundedAtMs).coerceAtLeast(0L)
    return elapsed >= timeout.delayMs
}

/**
 * Midnight-navy Bubble Chat App Lock overlay featuring ambient floating bubbles,
 * a swooping curved bottom card, biometric scan modal, and layered liquid wave reveal.
 */
@Composable
fun AppLockOverlay(
    onUnlockClick: () -> Unit,
    unlockPhase: BubbleUnlockPhase = BubbleUnlockPhase.IDLE,
    onCancelUnlock: (() -> Unit)? = null,
    onWaveMidpoint: () -> Unit = {},
    onWaveFinished: () -> Unit = {},
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val showLockBackdrop = unlockPhase != BubbleUnlockPhase.WAVE_REVEAL

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_lock_overlay")
    ) {
        if (showLockBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A162C),
                                TelegramDarkBackground,
                                Color(0xFF060C18)
                            )
                        )
                    )
            ) {
                BubbleAmbientField(modifier = Modifier.fillMaxSize())

                // Upper hero zone with Bubble Chat orb logo
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 64.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF5CC6FF).copy(alpha = 0.24f),
                                            UniversPrimary.copy(alpha = 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        BrandMark(
                            size = 86.dp,
                            enableIdleFloat = true,
                            contentDescription = "Bubble Chat"
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Bubble Chat",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0x225CC6FF),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFF5CC6FF),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Private & Locked",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD6E9FF)
                            )
                        }
                    }
                }

                // Swooping curved bottom panel anchored at the bottom
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val sheetPath = Path().apply {
                            moveTo(0f, 54.dp.toPx())
                            cubicTo(
                                w * 0.28f, -10.dp.toPx(),
                                w * 0.68f, 92.dp.toPx(),
                                w, 18.dp.toPx()
                            )
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(
                            path = sheetPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF162744),
                                    TelegramDarkCardSurface,
                                    Color(0xFF0E1A30)
                                )
                            )
                        )
                        val rimPath = Path().apply {
                            moveTo(0f, 54.dp.toPx())
                            cubicTo(
                                w * 0.28f, -10.dp.toPx(),
                                w * 0.68f, 92.dp.toPx(),
                                w, 18.dp.toPx()
                            )
                        }
                        drawPath(
                            path = rimPath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF5CC6FF).copy(alpha = 0.55f),
                                    UniversPrimary.copy(alpha = 0.45f),
                                    Color(0xFF7B8FFF).copy(alpha = 0.40f)
                                )
                            ),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .navigationBarsPadding()
                            .padding(horizontal = 28.dp)
                            .padding(bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Welcome Back",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Verify your identity to unlock your messages",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA6BBD9),
                            textAlign = TextAlign.Center
                        )
                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.errorRed,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = onUnlockClick,
                            enabled = unlockPhase == BubbleUnlockPhase.IDLE,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UniversPrimary,
                                contentColor = Color.White,
                                disabledContainerColor = UniversPrimary.copy(alpha = 0.5f),
                                disabledContentColor = Color.White.copy(alpha = 0.7f)
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 6.dp,
                                pressedElevation = 2.dp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("app_lock_unlock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Unlock with Biometrics",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.1.sp
                                )
                            )
                        }
                    }
                }
            }
        }

        // Scanning -> Processing ring -> Unlocked checkmark floating glass modal
        BubbleUnlockModalOverlay(
            phase = unlockPhase,
            onCancel = onCancelUnlock
        )

        // Full-screen layered Bubble liquid wave wipe into the Chats screen
        BubbleWaveTransitionOverlay(
            visible = unlockPhase == BubbleUnlockPhase.WAVE_REVEAL,
            showBrandOrb = true,
            onMidpoint = onWaveMidpoint,
            onFinished = onWaveFinished
        )
    }
}
