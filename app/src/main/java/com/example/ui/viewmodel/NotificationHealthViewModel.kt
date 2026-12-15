package com.example.ui.viewmodel

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.notifications.FcmTokenManager
import com.example.notifications.NotificationHelper
import com.example.notifications.PushBackendHealthStatus
import com.example.notifications.PushNotificationDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class NotificationHealthUiState(
    val hasNotifPermission: Boolean = false,
    val pushBackendHealth: PushBackendHealthStatus? = null,
    val isCheckingPushServer: Boolean = false,
    val fcmToken: String? = null,
    val isRefreshingToken: Boolean = false,
    val isMessagesChannelEnabled: Boolean = true,
    val isCallsChannelEnabled: Boolean = true,
    val testFeedback: String? = null
)

class NotificationHealthViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext: Context = app.applicationContext

    private val _uiState = MutableStateFlow(
        NotificationHealthUiState(
            hasNotifPermission = NotificationHelper.hasNotificationPermission(appContext)
        )
    )
    val uiState: StateFlow<NotificationHealthUiState> = _uiState.asStateFlow()

    init {
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            val (permissionGranted, cachedToken, channels) = withContext(Dispatchers.IO) {
                val perm = NotificationHelper.hasNotificationPermission(appContext)
                val cached = FcmTokenManager.getLastSyncedToken(appContext)
                val (msgEnabled, callsEnabled) = readChannelStates()
                Triple(perm, cached, msgEnabled to callsEnabled)
            }
            _uiState.update {
                it.copy(
                    hasNotifPermission = permissionGranted,
                    fcmToken = cachedToken ?: it.fcmToken,
                    isMessagesChannelEnabled = channels.first,
                    isCallsChannelEnabled = channels.second,
                    isCheckingPushServer = true
                )
            }

            if (cachedToken.isNullOrBlank()) {
                val liveToken = withContext(Dispatchers.IO) {
                    FcmTokenManager.fetchCurrentToken()
                }
                if (!liveToken.isNullOrBlank()) {
                    _uiState.update { it.copy(fcmToken = liveToken) }
                }
            }

            val health = withContext(Dispatchers.IO) {
                PushNotificationDispatcher.checkBackendHealth()
            }
            _uiState.update {
                it.copy(
                    pushBackendHealth = health,
                    isCheckingPushServer = false
                )
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        val resolved = granted || NotificationHelper.hasNotificationPermission(appContext)
        _uiState.update { it.copy(hasNotifPermission = resolved) }
    }

    fun recheckPushServer() {
        if (_uiState.value.isCheckingPushServer) return
        _uiState.update { it.copy(isCheckingPushServer = true) }
        viewModelScope.launch {
            val health = withContext(Dispatchers.IO) {
                PushNotificationDispatcher.checkBackendHealth()
            }
            _uiState.update {
                it.copy(
                    pushBackendHealth = health,
                    isCheckingPushServer = false
                )
            }
        }
    }

    fun refreshFcmToken(currentUserId: String) {
        if (_uiState.value.isRefreshingToken) return
        _uiState.update { it.copy(isRefreshingToken = true) }
        viewModelScope.launch {
            val refreshed = withContext(Dispatchers.IO) {
                FcmTokenManager.syncDeviceToken(appContext, currentUserId)
                FcmTokenManager.fetchCurrentToken()
            }
            _uiState.update {
                it.copy(
                    fcmToken = refreshed ?: it.fcmToken,
                    isRefreshingToken = false
                )
            }
        }
    }

    fun setTestFeedback(message: String?) {
        _uiState.update { it.copy(testFeedback = message) }
    }

    private fun readChannelStates(): Pair<Boolean, Boolean> {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return true to true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true to true
        val msgCh = nm.getNotificationChannel(NotificationHelper.CHANNEL_MESSAGES)
        val callCh = nm.getNotificationChannel(NotificationHelper.CHANNEL_CALLS)
        val msgEnabled = msgCh == null || msgCh.importance != NotificationManager.IMPORTANCE_NONE
        val callsEnabled = callCh == null || callCh.importance != NotificationManager.IMPORTANCE_NONE
        return msgEnabled to callsEnabled
    }
}
