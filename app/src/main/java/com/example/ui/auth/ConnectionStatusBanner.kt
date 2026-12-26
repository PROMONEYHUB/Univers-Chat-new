package com.example.ui.auth

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.bouncyPressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NetworkConnectivityState {
    CONNECTED,
    DISCONNECTED
}

enum class OtpServiceReachability {
    CHECKING,
    REACHABLE,
    UNREACHABLE
}

@androidx.compose.runtime.Immutable
data class AuthConnectionState(
    val networkState: NetworkConnectivityState = NetworkConnectivityState.CONNECTED,
    val otpServiceState: OtpServiceReachability = OtpServiceReachability.CHECKING,
    val lastCheckedTimestamp: Long = 0L
)

@Composable
fun rememberAuthConnectionState(): Pair<AuthConnectionState, () -> Unit> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var connectionState by remember {
        mutableStateOf(
            AuthConnectionState(
                networkState = if (checkDeviceOnline(context)) NetworkConnectivityState.CONNECTED else NetworkConnectivityState.DISCONNECTED,
                otpServiceState = OtpServiceReachability.CHECKING,
                lastCheckedTimestamp = System.currentTimeMillis()
            )
        )
    }

    val triggerCheck: () -> Unit = {
        coroutineScope.launch {
            val isOnline = checkDeviceOnline(context)
            if (!isOnline) {
                connectionState = connectionState.copy(
                    networkState = NetworkConnectivityState.DISCONNECTED,
                    otpServiceState = OtpServiceReachability.UNREACHABLE,
                    lastCheckedTimestamp = System.currentTimeMillis()
                )
            } else {
                connectionState = connectionState.copy(
                    networkState = NetworkConnectivityState.CONNECTED,
                    otpServiceState = OtpServiceReachability.CHECKING
                )
                val isServiceUp = WhatsAppOtpClient.checkServiceReachability()
                connectionState = connectionState.copy(
                    networkState = NetworkConnectivityState.CONNECTED,
                    otpServiceState = if (isServiceUp) OtpServiceReachability.REACHABLE else OtpServiceReachability.UNREACHABLE,
                    lastCheckedTimestamp = System.currentTimeMillis()
                )
            }
        }
    }

    // Monitor Android Network Connectivity callback
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                coroutineScope.launch {
                    val isOnline = checkDeviceOnline(context)
                    connectionState = connectionState.copy(
                        networkState = if (isOnline) NetworkConnectivityState.CONNECTED else NetworkConnectivityState.DISCONNECTED
                    )
                    if (isOnline) {
                        val isServiceUp = WhatsAppOtpClient.checkServiceReachability()
                        connectionState = connectionState.copy(
                            otpServiceState = if (isServiceUp) OtpServiceReachability.REACHABLE else OtpServiceReachability.UNREACHABLE,
                            lastCheckedTimestamp = System.currentTimeMillis()
                        )
                    } else {
                        connectionState = connectionState.copy(
                            otpServiceState = OtpServiceReachability.UNREACHABLE
                        )
                    }
                }
            }

            override fun onLost(network: Network) {
                coroutineScope.launch {
                    connectionState = connectionState.copy(
                        networkState = NetworkConnectivityState.DISCONNECTED,
                        otpServiceState = OtpServiceReachability.UNREACHABLE,
                        lastCheckedTimestamp = System.currentTimeMillis()
                    )
                }
            }
        }

        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            // Fallback gracefully on environments with restricted permissions
        }

        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Ignore if unregistration fails
            }
        }
    }

    // Initial check on load + periodic gentle refresh every 30 seconds
    LaunchedEffect(Unit) {
        triggerCheck()
        while (true) {
            delay(30_000L)
            triggerCheck()
        }
    }

    return Pair(connectionState, triggerCheck)
}

private fun checkDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Clean, restrained connection status banner for the login & OTP screens.
 * Informs the user whether they have a stable internet connection and if the
 * OTP service is currently reachable.
 */
@Composable
fun AuthConnectionStatusBanner(
    connectionState: AuthConnectionState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDisconnected = connectionState.networkState == NetworkConnectivityState.DISCONNECTED
    val isServiceChecking = connectionState.otpServiceState == OtpServiceReachability.CHECKING
    val isServiceReachable = connectionState.otpServiceState == OtpServiceReachability.REACHABLE
    val isServiceUnreachable = connectionState.otpServiceState == OtpServiceReachability.UNREACHABLE

    val containerColor = when {
        isDisconnected -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        isServiceUnreachable -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.90f)
        isServiceChecking -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
    }

    val contentColor = when {
        isDisconnected -> MaterialTheme.colorScheme.onErrorContainer
        isServiceUnreachable -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusDotColor = when {
        isDisconnected -> MaterialTheme.colorScheme.onSurface
        isServiceUnreachable -> MaterialTheme.colorScheme.onSurfaceVariant
        isServiceChecking -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    val statusTitle = when {
        isDisconnected -> "No Internet Connection"
        isServiceUnreachable -> "OTP Service Connecting"
        isServiceChecking -> "Checking Connection"
        else -> "Service Ready"
    }

    val statusSubtitle = when {
        isDisconnected -> "Please check your Wi-Fi or mobile data to receive login codes."
        isServiceUnreachable -> "The verification service is waking up or temporarily unreachable."
        isServiceChecking -> "Verifying internet connection and OTP service status…"
        else -> "Internet connected · OTP service reachable"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("connection_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status icon or dot
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                        if (isServiceReachable && !isDisconnected) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusDotColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = contentColor.copy(alpha = 0.85f),
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Refresh / Retry button (enforcing >= 48.dp touch target)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .bouncyPressScale(0.92f)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        enabled = !isServiceChecking,
                        onClick = onRetry
                    )
                    .testTag("connection_status_retry_button")
            ) {
                if (isServiceChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry connection check",
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
