package com.example.presence

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.repository.MessagingRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * High-reliability Presence Coordinator for WhatsApp-grade presence accuracy.
 *
 * Mandates:
 * 1. Online status is TRUE ONLY when the user's app is actively in foreground with verified connectivity.
 * 2. Sends heartbeats every 25 seconds while foregrounded to refresh lastSeenAt.
 * 3. Immediately transitions user to OFFLINE (isOnline=false, lastSeenAt=now) when:
 *    - App goes to background or closes
 *    - Network connection is lost
 *    - User logs out
 * 4. Stale presence threshold: Peers treat presence as OFFLINE if heartbeat is older than 65s.
 */
class PresenceCoordinator(
    private val context: Context,
    private val repository: MessagingRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    private var isAppInForeground = false
    private var isNetworkAvailable = false

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            isNetworkAvailable = true
            evaluatePresenceState()
        }

        override fun onLost(network: Network) {
            isNetworkAvailable = false
            evaluatePresenceState()
        }
    }

    init {
        registerNetworkCallback()
    }

    private fun registerNetworkCallback() {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
            isNetworkAvailable = checkDeviceOnline()
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback for presence", e)
            isNetworkAvailable = true
        }
    }

    fun unregister() {
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {}
        cancelHeartbeat()
    }

    fun onAppForeground() {
        isAppInForeground = true
        isNetworkAvailable = checkDeviceOnline()
        evaluatePresenceState()
    }

    fun onAppBackground() {
        isAppInForeground = false
        evaluatePresenceState()
    }

    fun onUserSignOut(onComplete: (() -> Unit)? = null) {
        isAppInForeground = false
        cancelHeartbeat()
        scope.launch {
            try {
                repository.setOnlinePresence(isOnline = false)
            } catch (_: Exception) {}
            onComplete?.invoke()
        }
    }

    private fun evaluatePresenceState() {
        val currentUser = runCatching { com.example.FirebaseBootstrap.auth(context).currentUser }.getOrNull()
        val shouldBeOnline = isAppInForeground && isNetworkAvailable && currentUser != null
        if (shouldBeOnline) {
            startHeartbeat()
        } else {
            cancelHeartbeat()
            if (currentUser != null) {
                scope.launch {
                    try {
                        repository.setOnlinePresence(isOnline = false)
                    } catch (e: Exception) {
                        Log.d(TAG, "Offline transition failed or aborted: ${e.message}")
                    }
                }
            }
        }
    }

    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            // Write initial online pulse immediately
            try {
                repository.setOnlinePresence(isOnline = true)
            } catch (e: Exception) {
                Log.d(TAG, "Initial online presence pulse failed: ${e.message}")
            }

            // Recurring 25-second heartbeat
            while (isActive && isAppInForeground && isNetworkAvailable) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (!isActive || !isAppInForeground || !isNetworkAvailable) break
                try {
                    repository.setOnlinePresence(isOnline = true)
                } catch (e: Exception) {
                    Log.d(TAG, "Presence heartbeat pulse failed: ${e.message}")
                }
            }
        }
    }

    private fun cancelHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun checkDeviceOnline(): Boolean {
        val cm = connectivityManager ?: return false
        val activeNet = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNet) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val TAG = "PresenceCoordinator"
        const val HEARTBEAT_INTERVAL_MS = 25_000L
        const val STALE_PRESENCE_THRESHOLD_MS = 65_000L
    }
}
