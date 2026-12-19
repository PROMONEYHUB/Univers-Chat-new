package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Lightweight iOS Taptic Engine-inspired haptic feedback helper backed by Android View haptics.
 * Uses system View.performHapticFeedback (no VIBRATE permission required and respects user settings).
 */
class IosHaptics(
    private val view: View,
    private val enabled: Boolean = true
) {

    /** Crisp light tap for buttons, cards, and navigation actions. */
    fun lightTap() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }

    fun light() = lightTap()

    /** Subtle detent tick for segmented tabs, dock navigation, reactions, polls, and swipe thresholds. */
    fun selectionTick() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun selection() = selectionTick()

    fun tick() = selectionTick()

    /** Medium tactile bump for long-press actions, destructive confirmations, and swipe-to-delete. */
    fun impactMedium() {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun medium() = impactMedium()

    /** Affirmative pulse when sending messages, sharing media/polls, or saving changes. */
    fun success() {
        if (!enabled) return
        val code = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> HapticFeedbackConstants.CONTEXT_CLICK
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }

    /** Soft error haptic for failures, invalid OTP, and rejected actions. */
    fun error() {
        if (!enabled) return
        val code = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.REJECT
            else -> HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

@Composable
fun rememberIosHaptics(): IosHaptics {
    val view = LocalView.current
    val enabled = LocalHapticsEnabled.current
    return remember(view, enabled) { IosHaptics(view, enabled) }
}
