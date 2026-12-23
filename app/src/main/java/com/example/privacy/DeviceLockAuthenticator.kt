package com.example.privacy

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

sealed interface DeviceLockAuthResult {
    data object Success : DeviceLockAuthResult
    data object Cancelled : DeviceLockAuthResult
    data object UnavailableNoLockScreen : DeviceLockAuthResult
    data class Error(val message: String) : DeviceLockAuthResult
}

/**
 * Native device biometric / PIN / pattern authenticator requiring zero external libraries.
 *
 * Uses platform android.hardware.biometrics.BiometricPrompt on API 28+ (allowing device credential
 * on API 30+) and reports UnavailableNoLockScreen honestly when no lock screen is enrolled.
 */
object DeviceLockAuthenticator {

    fun isDeviceSecure(context: Context): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return false
        return runCatching { keyguard.isDeviceSecure }.getOrDefault(false)
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        cancellationSignal: CancellationSignal? = null,
        onResult: (DeviceLockAuthResult) -> Unit
    ) {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isSecure = runCatching { keyguard?.isDeviceSecure == true }.getOrDefault(false)

        if (!isSecure) {
            onResult(DeviceLockAuthResult.UnavailableNoLockScreen)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val activity = context.findActivity()
            if (activity == null) {
                onResult(DeviceLockAuthResult.Error("Unable to open biometric prompt."))
                return
            }
            runCatching {
                val activeSignal = cancellationSignal ?: CancellationSignal()
                val builder = BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setSubtitle(subtitle)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    builder.setNegativeButton(
                        "Cancel",
                        ContextCompat.getMainExecutor(activity)
                    ) { _, _ ->
                        onResult(DeviceLockAuthResult.Cancelled)
                    }
                }

                builder.build().authenticate(
                    activeSignal,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onResult(DeviceLockAuthResult.Success)
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            ) {
                                onResult(DeviceLockAuthResult.Cancelled)
                            } else {
                                val msg = errString?.toString()?.takeIf { it.isNotBlank() }
                                    ?: "Authentication failed."
                                onResult(DeviceLockAuthResult.Error(msg))
                            }
                        }

                        override fun onAuthenticationFailed() {
                            // System prompt stays open so the user can retry.
                        }
                    }
                )
            }.onFailure { err ->
                onResult(DeviceLockAuthResult.Error(err.localizedMessage ?: "Biometric prompt unavailable."))
            }
        } else {
            onResult(DeviceLockAuthResult.Error("Biometric unlock requires Android 9 or newer."))
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
