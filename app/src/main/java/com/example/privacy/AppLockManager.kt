package com.example.privacy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.auth.BrandMark
import com.example.ui.components.BubbleUnlockModalOverlay
import com.example.ui.components.BubbleUnlockPhase
import com.example.ui.components.BubbleWaveTransitionOverlay
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily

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
            val cardSurface = when {
                tokens.isOled -> Color(0xFF0A0A0A)
                tokens.isDark -> tokens.surfaceElevated
                else -> Color(0xFFFFFFFF)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.canvasBase)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top minimal status badge matching AuthHeroScreen
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(CircleShape)
                        .background(cardSurface)
                        .border(0.8.dp, tokens.borderArchitectural, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "PRIVATE & LOCKED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.1.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textSecondary
                    )
                }

                // Centered monochrome identity lockup
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(cardSurface)
                            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(26.dp))
                    ) {
                        BrandMark(
                            size = 48.dp,
                            enableIdleFloat = true,
                            contentDescription = "Bubble Chat"
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Bubble Chat",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.0).sp
                        ),
                        color = tokens.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Verify your identity to unlock your messages.",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily
                        ),
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardSurface)
                                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Bottom high-contrast monochrome unlock dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onUnlockClick,
                        enabled = unlockPhase == BubbleUnlockPhase.IDLE,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accentBlue,
                            contentColor = tokens.onAccent,
                            disabledContainerColor = tokens.accentBlue.copy(alpha = 0.28f),
                            disabledContentColor = tokens.textSecondary
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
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
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                        )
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
