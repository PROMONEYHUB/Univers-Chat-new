package com.example.privacy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.example.ui.theme.LocalGlassTokens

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

@Composable
fun AppLockOverlay(
    onUnlockClick: () -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
            .padding(horizontal = 32.dp)
            .testTag("app_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(tokens.accentBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = tokens.accentBlue,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Univers Chat is locked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Verify your identity to continue",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.errorRed,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accentBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("app_lock_unlock_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Unlock",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
