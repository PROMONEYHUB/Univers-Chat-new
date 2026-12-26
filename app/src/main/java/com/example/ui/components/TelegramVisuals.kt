package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.privacy.AppLockTimeout
import com.example.privacy.GravityVector
import com.example.privacy.TiltApplyTo
import com.example.privacy.TiltSensitivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class UniversPreferencesState(context: Context) {
    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Theme: true = Dark/OLED, false = Light, null = System
    var nightModeOverride by mutableStateOf<Boolean?>(true)
        private set

    // True when the user selects pure pitch-black OLED dark mode
    var oledDarkEnabled by mutableStateOf(false)
        private set

    // Font size: "small" | "default" | "large"
    var fontSizeMode by mutableStateOf(FONT_SIZE_DEFAULT)
        private set

    // Accent color: "CORAL" | "AMBER" | "SAGE" | "ROSE" | "INK"
    var accentThemeKey by mutableStateOf(DEFAULT_ACCENT_KEY)
        private set

    val fontScaleMultiplier: Float
        get() = when (fontSizeMode) {
            FONT_SIZE_SMALL -> 0.88f
            FONT_SIZE_LARGE -> 1.15f
            else -> 1.0f
        }

    // Chat preferences
    var enterKeySends by mutableStateOf(false)
        private set

    var saveReceivedPhotos by mutableStateOf(false)
        private set

    // "wifi" | "always" | "never"
    var mediaAutoDownload by mutableStateOf(MEDIA_WIFI)
        private set

    var lowDataMode by mutableStateOf(false)
        private set

    // Notification preferences
    var messagesNotificationsEnabled by mutableStateOf(true)
        private set

    var groupsNotificationsEnabled by mutableStateOf(true)
        private set

    var callsNotificationsEnabled by mutableStateOf(true)
        private set

    var contactJoinedNotifications by mutableStateOf(true)
        private set

    var inAppBannersEnabled by mutableStateOf(true)
        private set

    var inAppSoundsEnabled by mutableStateOf(true)
        private set

    var showMessagePreviews by mutableStateOf(true)
        private set

    var vibrateEnabled by mutableStateOf(true)
        private set

    // Privacy preferences
    // "everyone" | "nobody"
    var lastSeenOnlineVisibility by mutableStateOf(VISIBILITY_EVERYONE)
        private set

    var readReceiptsEnabled by mutableStateOf(true)
        private set

    var typingIndicatorEnabled by mutableStateOf(true)
        private set

    // "everyone" | "nobody"
    var whoCanFindByUsername by mutableStateOf(VISIBILITY_EVERYONE)
        private set

    var syncContactsEnabled by mutableStateOf(true)
        private set

    var notifyContactsOnJoin by mutableStateOf(true)
        private set

    var linkPreviewsEnabled by mutableStateOf(true)
        private set

    var strictContactPrivacy by mutableStateOf(true)
        private set

    var allowStrangerCalls by mutableStateOf(false)
        private set

    // Tilt protection (stored locally only; never uploaded)
    var tiltProtectionEnabled by mutableStateOf(false)
        private set

    var tiltProtectionSensitivity by mutableStateOf(TiltSensitivity.MEDIUM)
        private set

    var tiltProtectionApplyTo by mutableStateOf(TiltApplyTo.ALL_CHATS)
        private set

    var tiltBaselineVector by mutableStateOf<GravityVector?>(null)
        private set

    // Feel & accessibility preferences
    var hapticsEnabled by mutableStateOf(true)
        private set

    var reduceMotionEnabled by mutableStateOf(false)
        private set

    var reduceEffectsEnabled by mutableStateOf(false)
        private set

    // Per-conversation message drafts persisted locally
    var chatDrafts by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    // Conversations where the user explicitly turned OFF notification previews ("Encrypted message").
    // Default is empty -> every chat shows normal message previews by default.
    var chatPreviewHiddenIds by mutableStateOf<Set<String>>(emptySet())
        private set

    // Conversations hidden behind the biometric Locked Chats folder (stored locally only).
    var hiddenConversationIds by mutableStateOf<Set<String>>(emptySet())
        private set

    // Preferred voice message playback speed: 1.0f, 1.5f, or 2.0f
    var voicePlaybackSpeed by mutableStateOf(1.0f)
        private set

    // Biometric App Lock settings
    var appLockEnabled by mutableStateOf(false)
        private set
    var appLockTimeout by mutableStateOf(AppLockTimeout.IMMEDIATE)
        private set

    // Per-conversation wallpaper overrides ("preset:<id>" or "file:<path>")
    var chatWallpapers by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            val rawNight = prefs.getInt(KEY_NIGHT_MODE, 1)
            val night = when (rawNight) {
                1, 2 -> true
                0 -> false
                -1 -> null
                else -> true
            }
            val oled = rawNight == 2
            LoadedPrefs(
                nightMode = night,
                oledDark = oled,
                fontSizeMode = prefs.getString(KEY_FONT_SIZE_MODE, FONT_SIZE_DEFAULT) ?: FONT_SIZE_DEFAULT,
                accentThemeKey = prefs.getString(KEY_ACCENT_THEME, DEFAULT_ACCENT_KEY) ?: DEFAULT_ACCENT_KEY,
                enterKeySends = prefs.getBoolean(KEY_ENTER_KEY_SENDS, false),
                saveReceivedPhotos = prefs.getBoolean(KEY_SAVE_RECEIVED_PHOTOS, false),
                mediaAutoDownload = prefs.getString(KEY_MEDIA_AUTO_DOWNLOAD, MEDIA_WIFI) ?: MEDIA_WIFI,
                lowDataMode = prefs.getBoolean(KEY_LOW_DATA_MODE, false),
                messagesNotif = prefs.getBoolean(KEY_MSG_NOTIF, true),
                groupsNotif = prefs.getBoolean(KEY_GROUP_NOTIF, true),
                callsNotif = prefs.getBoolean(KEY_CALL_NOTIF, true),
                contactJoinedNotif = prefs.getBoolean(KEY_CONTACT_JOINED_NOTIF, true),
                banners = prefs.getBoolean(KEY_IN_APP_BANNERS, true),
                inAppSounds = prefs.getBoolean(KEY_IN_APP_SOUNDS, true),
                previews = prefs.getBoolean(KEY_MESSAGE_PREVIEWS, true),
                vibrate = prefs.getBoolean(KEY_VIBRATE, true),
                lastSeenVisibility = prefs.getString(KEY_LAST_SEEN, VISIBILITY_EVERYONE) ?: VISIBILITY_EVERYONE,
                readReceipts = prefs.getBoolean(KEY_READ_RECEIPTS, true),
                typingIndicator = prefs.getBoolean(KEY_TYPING_INDICATOR, true),
                findByUsername = prefs.getString(KEY_FIND_BY_USERNAME, VISIBILITY_EVERYONE) ?: VISIBILITY_EVERYONE,
                syncContacts = prefs.getBoolean(KEY_SYNC_CONTACTS, true),
                notifyOnJoin = prefs.getBoolean(KEY_NOTIFY_ON_JOIN, true),
                linkPreviews = prefs.getBoolean(KEY_LINK_PREVIEWS, true),
                strictContacts = prefs.getBoolean(KEY_STRICT_CONTACTS, true),
                strangerCalls = prefs.getBoolean(KEY_STRANGER_CALLS, false),
                tiltProtectionEnabled = prefs.getBoolean(KEY_TILT_ENABLED, false),
                tiltProtectionSensitivity = TiltSensitivity.fromKey(prefs.getString(KEY_TILT_SENSITIVITY, TiltSensitivity.MEDIUM.key)),
                tiltProtectionApplyTo = TiltApplyTo.fromKey(prefs.getString(KEY_TILT_APPLY_TO, TiltApplyTo.ALL_CHATS.key)),
                tiltBaselineVector = if (prefs.getBoolean(KEY_TILT_CALIBRATED, false)) {
                    GravityVector(
                        x = prefs.getFloat(KEY_TILT_BASE_X, 0f),
                        y = prefs.getFloat(KEY_TILT_BASE_Y, 0f),
                        z = prefs.getFloat(KEY_TILT_BASE_Z, 0f)
                    ).normalized()
                } else {
                    null
                },
                hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
                reduceMotionEnabled = prefs.getBoolean(KEY_REDUCE_MOTION_ENABLED, false),
                reduceEffectsEnabled = prefs.getBoolean(KEY_REDUCE_EFFECTS_ENABLED, false),
                drafts = prefs.all
                    .filterKeys { it.startsWith(KEY_DRAFT_PREFIX) }
                    .mapNotNull { (k, v) ->
                        val text = (v as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        k.removePrefix(KEY_DRAFT_PREFIX) to text
                    }.toMap(),
                chatPreviewHiddenIds = prefs.all
                    .filterKeys { it.startsWith(KEY_CHAT_PREVIEW_PREFIX) }
                    .mapNotNull { (k, v) ->
                        if (v == false) k.removePrefix(KEY_CHAT_PREVIEW_PREFIX) else null
                    }.toSet(),
                hiddenConversationIds = prefs.getStringSet(KEY_HIDDEN_CHAT_IDS, emptySet()).orEmpty().toSet(),
                voicePlaybackSpeed = prefs.getFloat(KEY_VOICE_PLAYBACK_SPEED, 1.0f)
                    .takeIf { it == 1.0f || it == 1.5f || it == 2.0f } ?: 1.0f,
                appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false),
                appLockTimeout = AppLockTimeout.fromKey(prefs.getString(KEY_APP_LOCK_TIMEOUT, AppLockTimeout.IMMEDIATE.key)),
                chatWallpapers = prefs.all
                    .filterKeys { it.startsWith(KEY_CHAT_WALLPAPER_PREFIX) }
                    .mapNotNull { (k, v) ->
                        val str = (v as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        k.removePrefix(KEY_CHAT_WALLPAPER_PREFIX) to str
                    }.toMap()
            )
        }
        nightModeOverride = loaded.nightMode
        oledDarkEnabled = loaded.oledDark
        fontSizeMode = loaded.fontSizeMode
        accentThemeKey = loaded.accentThemeKey
        enterKeySends = loaded.enterKeySends
        saveReceivedPhotos = loaded.saveReceivedPhotos
        mediaAutoDownload = loaded.mediaAutoDownload
        lowDataMode = loaded.lowDataMode
        messagesNotificationsEnabled = loaded.messagesNotif
        groupsNotificationsEnabled = loaded.groupsNotif
        callsNotificationsEnabled = loaded.callsNotif
        contactJoinedNotifications = loaded.contactJoinedNotif
        inAppBannersEnabled = loaded.banners
        inAppSoundsEnabled = loaded.inAppSounds
        showMessagePreviews = loaded.previews
        vibrateEnabled = loaded.vibrate
        lastSeenOnlineVisibility = loaded.lastSeenVisibility
        readReceiptsEnabled = loaded.readReceipts
        typingIndicatorEnabled = loaded.typingIndicator
        whoCanFindByUsername = loaded.findByUsername
        syncContactsEnabled = loaded.syncContacts
        notifyContactsOnJoin = loaded.notifyOnJoin
        linkPreviewsEnabled = loaded.linkPreviews
        strictContactPrivacy = loaded.strictContacts
        allowStrangerCalls = loaded.strangerCalls
        tiltProtectionEnabled = loaded.tiltProtectionEnabled
        tiltProtectionSensitivity = loaded.tiltProtectionSensitivity
        tiltProtectionApplyTo = loaded.tiltProtectionApplyTo
        tiltBaselineVector = loaded.tiltBaselineVector
        hapticsEnabled = loaded.hapticsEnabled
        reduceMotionEnabled = loaded.reduceMotionEnabled
        reduceEffectsEnabled = loaded.reduceEffectsEnabled
        chatDrafts = loaded.drafts
        chatPreviewHiddenIds = loaded.chatPreviewHiddenIds
        hiddenConversationIds = loaded.hiddenConversationIds
        voicePlaybackSpeed = loaded.voicePlaybackSpeed
        appLockEnabled = loaded.appLockEnabled
        appLockTimeout = loaded.appLockTimeout
        chatWallpapers = loaded.chatWallpapers
    }

    fun toggleNightMode(currentlyDark: Boolean) {
        setNightMode(night = !currentlyDark, oled = false)
    }

    fun setNightMode(night: Boolean?, oled: Boolean = false) {
        val effectiveOled = night == true && oled
        nightModeOverride = night
        oledDarkEnabled = effectiveOled
        val stored = when {
            effectiveOled -> 2
            night == true -> 1
            night == false -> 0
            else -> -1
        }
        ioScope.launch {
            prefs.edit().putInt(KEY_NIGHT_MODE, stored).apply()
        }
    }

    fun setThemeMode(mode: String) {
        when (mode.lowercase()) {
            "light" -> setNightMode(night = false, oled = false)
            "dark" -> setNightMode(night = true, oled = false)
            "oled" -> setNightMode(night = true, oled = true)
            else -> setNightMode(night = null, oled = false)
        }
    }

    fun currentThemeMode(): String = when {
        nightModeOverride == true && oledDarkEnabled -> "oled"
        nightModeOverride == true -> "dark"
        nightModeOverride == false -> "light"
        else -> "system"
    }

    fun updateFontSizeMode(mode: String) {
        val normalized = when (mode.lowercase()) {
            FONT_SIZE_SMALL -> FONT_SIZE_SMALL
            FONT_SIZE_LARGE -> FONT_SIZE_LARGE
            else -> FONT_SIZE_DEFAULT
        }
        fontSizeMode = normalized
        ioScope.launch {
            prefs.edit().putString(KEY_FONT_SIZE_MODE, normalized).apply()
        }
    }

    fun updateAccentTheme(key: String) {
        val normalized = com.example.ui.theme.UniversAccentTheme.fromKey(key).name
        accentThemeKey = normalized
        ioScope.launch {
            prefs.edit().putString(KEY_ACCENT_THEME, normalized).apply()
        }
    }

    fun updateEnterKeySends(enabled: Boolean) {
        enterKeySends = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_ENTER_KEY_SENDS, enabled).apply()
        }
    }

    fun updateSaveReceivedPhotos(enabled: Boolean) {
        saveReceivedPhotos = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_SAVE_RECEIVED_PHOTOS, enabled).apply()
        }
    }

    fun updateMediaAutoDownload(mode: String) {
        val normalized = when (mode.lowercase()) {
            MEDIA_ALWAYS -> MEDIA_ALWAYS
            MEDIA_NEVER -> MEDIA_NEVER
            else -> MEDIA_WIFI
        }
        mediaAutoDownload = normalized
        ioScope.launch {
            prefs.edit().putString(KEY_MEDIA_AUTO_DOWNLOAD, normalized).apply()
        }
    }

    fun updateLowDataMode(enabled: Boolean) {
        lowDataMode = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_LOW_DATA_MODE, enabled).apply()
        }
    }

    fun updateMessagesNotifications(enabled: Boolean) {
        messagesNotificationsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_MSG_NOTIF, enabled).apply()
        }
    }

    fun updateGroupsNotifications(enabled: Boolean) {
        groupsNotificationsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_GROUP_NOTIF, enabled).apply()
        }
    }

    fun updateCallsNotifications(enabled: Boolean) {
        callsNotificationsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_CALL_NOTIF, enabled).apply()
        }
    }

    fun updateContactJoinedNotifications(enabled: Boolean) {
        contactJoinedNotifications = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_CONTACT_JOINED_NOTIF, enabled).apply()
        }
    }

    fun updateInAppBanners(enabled: Boolean) {
        inAppBannersEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_IN_APP_BANNERS, enabled).apply()
        }
    }

    fun updateInAppSounds(enabled: Boolean) {
        inAppSoundsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_IN_APP_SOUNDS, enabled).apply()
        }
    }

    fun updateShowMessagePreviews(enabled: Boolean) {
        showMessagePreviews = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_MESSAGE_PREVIEWS, enabled).apply()
        }
    }

    fun updateVibrate(enabled: Boolean) {
        vibrateEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_VIBRATE, enabled).apply()
        }
    }

    fun updateLastSeenOnlineVisibility(visibility: String) {
        val normalized = if (visibility == VISIBILITY_NOBODY) VISIBILITY_NOBODY else VISIBILITY_EVERYONE
        lastSeenOnlineVisibility = normalized
        ioScope.launch {
            prefs.edit().putString(KEY_LAST_SEEN, normalized).apply()
        }
    }

    fun updateReadReceiptsEnabled(enabled: Boolean) {
        readReceiptsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_READ_RECEIPTS, enabled).apply()
        }
    }

    fun updateTypingIndicatorEnabled(enabled: Boolean) {
        typingIndicatorEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_TYPING_INDICATOR, enabled).apply()
        }
    }

    fun updateWhoCanFindByUsername(visibility: String) {
        val normalized = if (visibility == VISIBILITY_NOBODY) VISIBILITY_NOBODY else VISIBILITY_EVERYONE
        whoCanFindByUsername = normalized
        ioScope.launch {
            prefs.edit().putString(KEY_FIND_BY_USERNAME, normalized).apply()
        }
    }

    fun updateSyncContactsEnabled(enabled: Boolean) {
        syncContactsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_SYNC_CONTACTS, enabled).apply()
        }
    }

    fun updateNotifyContactsOnJoin(enabled: Boolean) {
        notifyContactsOnJoin = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_NOTIFY_ON_JOIN, enabled).apply()
        }
    }

    fun updateStrictContactPrivacy(enabled: Boolean) {
        strictContactPrivacy = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_STRICT_CONTACTS, enabled).apply()
        }
    }

    fun updateAllowStrangerCalls(enabled: Boolean) {
        allowStrangerCalls = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_STRANGER_CALLS, enabled).apply()
        }
    }

    fun updateLinkPreviewsEnabled(enabled: Boolean) {
        linkPreviewsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_LINK_PREVIEWS, enabled).apply()
        }
    }

    fun updateTiltProtectionEnabled(enabled: Boolean) {
        tiltProtectionEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_TILT_ENABLED, enabled).apply()
        }
    }

    fun updateTiltProtectionSensitivity(sensitivity: TiltSensitivity) {
        tiltProtectionSensitivity = sensitivity
        ioScope.launch {
            prefs.edit().putString(KEY_TILT_SENSITIVITY, sensitivity.key).apply()
        }
    }

    fun updateTiltProtectionApplyTo(applyTo: TiltApplyTo) {
        tiltProtectionApplyTo = applyTo
        ioScope.launch {
            prefs.edit().putString(KEY_TILT_APPLY_TO, applyTo.key).apply()
        }
    }

    fun saveTiltBaselineVector(vector: GravityVector) {
        val normalized = vector.normalized() ?: return
        tiltBaselineVector = normalized
        ioScope.launch {
            prefs.edit()
                .putBoolean(KEY_TILT_CALIBRATED, true)
                .putFloat(KEY_TILT_BASE_X, normalized.x)
                .putFloat(KEY_TILT_BASE_Y, normalized.y)
                .putFloat(KEY_TILT_BASE_Z, normalized.z)
                .apply()
        }
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        hapticsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        }
    }

    fun updateReduceMotionEnabled(enabled: Boolean) {
        reduceMotionEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_REDUCE_MOTION_ENABLED, enabled).apply()
        }
    }

    fun updateReduceEffectsEnabled(enabled: Boolean) {
        reduceEffectsEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_REDUCE_EFFECTS_ENABLED, enabled).apply()
        }
    }

    fun draftFor(conversationId: String): String = chatDrafts[conversationId].orEmpty()

    fun updateDraft(conversationId: String, text: String) {
        if (conversationId.isBlank()) return
        val nextMap = chatDrafts.toMutableMap()
        if (text.isBlank()) {
            nextMap.remove(conversationId)
        } else {
            nextMap[conversationId] = text
        }
        chatDrafts = nextMap
        ioScope.launch {
            val editor = prefs.edit()
            if (text.isBlank()) {
                editor.remove("$KEY_DRAFT_PREFIX$conversationId")
            } else {
                editor.putString("$KEY_DRAFT_PREFIX$conversationId", text)
            }
            editor.apply()
        }
    }

    fun isChatNotificationPreviewEnabled(conversationId: String): Boolean {
        if (conversationId.isBlank()) return true
        return conversationId !in chatPreviewHiddenIds
    }

    fun setChatNotificationPreviewEnabled(conversationId: String, showPreview: Boolean) {
        if (conversationId.isBlank()) return
        val next = chatPreviewHiddenIds.toMutableSet()
        if (showPreview) {
            next.remove(conversationId)
        } else {
            next.add(conversationId)
        }
        chatPreviewHiddenIds = next
        ioScope.launch {
            prefs.edit().putBoolean("$KEY_CHAT_PREVIEW_PREFIX$conversationId", showPreview).apply()
        }
    }

    fun isConversationHidden(conversationId: String): Boolean {
        if (conversationId.isBlank()) return false
        return conversationId in hiddenConversationIds
    }

    fun setConversationHidden(conversationId: String, hidden: Boolean) {
        if (conversationId.isBlank()) return
        val next = hiddenConversationIds.toMutableSet()
        if (hidden) {
            next.add(conversationId)
        } else {
            next.remove(conversationId)
        }
        hiddenConversationIds = next.toSet()
        ioScope.launch {
            prefs.edit().putStringSet(KEY_HIDDEN_CHAT_IDS, next.toSet()).apply()
        }
    }

    fun updateVoicePlaybackSpeed(speed: Float) {
        val normalized = when {
            speed >= 1.9f -> 2.0f
            speed >= 1.4f -> 1.5f
            else -> 1.0f
        }
        voicePlaybackSpeed = normalized
        ioScope.launch {
            prefs.edit().putFloat(KEY_VOICE_PLAYBACK_SPEED, normalized).apply()
        }
    }

    fun updateAppLockEnabled(enabled: Boolean) {
        appLockEnabled = enabled
        ioScope.launch {
            prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
        }
    }

    fun updateAppLockTimeout(timeout: AppLockTimeout) {
        appLockTimeout = timeout
        ioScope.launch {
            prefs.edit().putString(KEY_APP_LOCK_TIMEOUT, timeout.key).apply()
        }
    }

    fun wallpaperFor(conversationId: String): String? {
        if (conversationId.isBlank()) return null
        return chatWallpapers[conversationId]
    }

    fun setChatWallpaper(conversationId: String, wallpaperValue: String?) {
        if (conversationId.isBlank()) return
        val next = chatWallpapers.toMutableMap()
        if (wallpaperValue.isNullOrBlank()) {
            next.remove(conversationId)
            chatWallpapers = next.toMap()
            ioScope.launch {
                prefs.edit().remove("$KEY_CHAT_WALLPAPER_PREFIX$conversationId").apply()
            }
        } else {
            next[conversationId] = wallpaperValue
            chatWallpapers = next.toMap()
            ioScope.launch {
                prefs.edit().putString("$KEY_CHAT_WALLPAPER_PREFIX$conversationId", wallpaperValue).apply()
            }
        }
    }

    fun clearAllLocal() {
        ioScope.launch {
            prefs.edit().clear().apply()
        }
    }

    private data class LoadedPrefs(
        val nightMode: Boolean?,
        val oledDark: Boolean,
        val fontSizeMode: String,
        val accentThemeKey: String,
        val enterKeySends: Boolean,
        val saveReceivedPhotos: Boolean,
        val mediaAutoDownload: String,
        val lowDataMode: Boolean,
        val messagesNotif: Boolean,
        val groupsNotif: Boolean,
        val callsNotif: Boolean,
        val contactJoinedNotif: Boolean,
        val banners: Boolean,
        val inAppSounds: Boolean,
        val previews: Boolean,
        val vibrate: Boolean,
        val lastSeenVisibility: String,
        val readReceipts: Boolean,
        val typingIndicator: Boolean,
        val findByUsername: String,
        val syncContacts: Boolean,
        val notifyOnJoin: Boolean,
        val linkPreviews: Boolean,
        val strictContacts: Boolean,
        val strangerCalls: Boolean,
        val tiltProtectionEnabled: Boolean,
        val tiltProtectionSensitivity: TiltSensitivity,
        val tiltProtectionApplyTo: TiltApplyTo,
        val tiltBaselineVector: GravityVector?,
        val hapticsEnabled: Boolean,
        val reduceMotionEnabled: Boolean,
        val reduceEffectsEnabled: Boolean,
        val drafts: Map<String, String>,
        val chatPreviewHiddenIds: Set<String>,
        val hiddenConversationIds: Set<String>,
        val voicePlaybackSpeed: Float,
        val appLockEnabled: Boolean,
        val appLockTimeout: AppLockTimeout,
        val chatWallpapers: Map<String, String>
    )

    companion object {
        const val PREFS_NAME = "univers_chat_prefs"
        const val FONT_SIZE_SMALL = "small"
        const val FONT_SIZE_DEFAULT = "default"
        const val FONT_SIZE_LARGE = "large"

        const val MEDIA_WIFI = "wifi"
        const val MEDIA_ALWAYS = "always"
        const val MEDIA_NEVER = "never"

        const val VISIBILITY_EVERYONE = "everyone"
        const val VISIBILITY_NOBODY = "nobody"

        const val DEFAULT_ACCENT_KEY = "NOIR"

        private const val KEY_NIGHT_MODE = "night_mode_override"
        private const val KEY_FONT_SIZE_MODE = "font_size_mode"
        private const val KEY_ACCENT_THEME = "accent_theme_key"
        private const val KEY_ENTER_KEY_SENDS = "enter_key_sends"
        private const val KEY_SAVE_RECEIVED_PHOTOS = "save_received_photos"
        private const val KEY_MEDIA_AUTO_DOWNLOAD = "media_auto_download"
        private const val KEY_LOW_DATA_MODE = "low_data_mode"
        private const val KEY_MSG_NOTIF = "messages_notifications_enabled"
        private const val KEY_GROUP_NOTIF = "groups_notifications_enabled"
        private const val KEY_CALL_NOTIF = "calls_notifications_enabled"
        private const val KEY_CONTACT_JOINED_NOTIF = "contact_joined_notifications"
        private const val KEY_IN_APP_BANNERS = "in_app_banners_enabled"
        private const val KEY_IN_APP_SOUNDS = "in_app_sounds_enabled"
        private const val KEY_MESSAGE_PREVIEWS = "show_message_previews"
        private const val KEY_VIBRATE = "vibrate_enabled"
        private const val KEY_LAST_SEEN = "last_seen_online_visibility"
        private const val KEY_READ_RECEIPTS = "read_receipts_enabled"
        private const val KEY_TYPING_INDICATOR = "typing_indicator_enabled"
        private const val KEY_FIND_BY_USERNAME = "who_can_find_by_username"
        private const val KEY_SYNC_CONTACTS = "sync_contacts_enabled"
        private const val KEY_NOTIFY_ON_JOIN = "notify_contacts_on_join"
        private const val KEY_LINK_PREVIEWS = "link_previews_enabled"
        private const val KEY_STRICT_CONTACTS = "strict_contact_privacy"
        private const val KEY_STRANGER_CALLS = "allow_stranger_calls"
        private const val KEY_TILT_ENABLED = "tilt_protection_enabled"
        private const val KEY_TILT_SENSITIVITY = "tilt_protection_sensitivity"
        private const val KEY_TILT_APPLY_TO = "tilt_protection_apply_to"
        private const val KEY_TILT_CALIBRATED = "tilt_protection_calibrated"
        private const val KEY_TILT_BASE_X = "tilt_protection_baseline_x"
        private const val KEY_TILT_BASE_Y = "tilt_protection_baseline_y"
        private const val KEY_TILT_BASE_Z = "tilt_protection_baseline_z"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_REDUCE_MOTION_ENABLED = "reduce_motion_enabled"
        private const val KEY_REDUCE_EFFECTS_ENABLED = "reduce_effects_enabled"
        private const val KEY_DRAFT_PREFIX = "chat_draft_"
        private const val KEY_CHAT_PREVIEW_PREFIX = "show_preview_chat_"
        private const val KEY_HIDDEN_CHAT_IDS = "hidden_chat_ids"
        private const val KEY_VOICE_PLAYBACK_SPEED = "voice_playback_speed"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_APP_LOCK_TIMEOUT = "app_lock_timeout"
        private const val KEY_CHAT_WALLPAPER_PREFIX = "chat_wallpaper_"
    }
}

typealias TelegramPreferencesState = UniversPreferencesState

@Composable
fun UniversChatWallpaper(
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    if (tokens.isOled) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
        )
    } else {
        val gradientColors = if (tokens.isDark) {
            listOf(Color(0xFF0A0A0A), Color(0xFF121212), Color(0xFF0A0A0A))
        } else {
            listOf(Color(0xFFF7F7F7), Color(0xFFF1F1F1), Color(0xFFF7F7F7))
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(gradientColors))
        ) {
            TelegramDoodlePattern(
                color = if (tokens.isDark) Color.White.copy(alpha = 0.036f) else Color.Black.copy(alpha = 0.042f),
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
fun TelegramChatWallpaper(
    modifier: Modifier = Modifier
) = UniversChatWallpaper(modifier)

@Composable
fun UniversLogoMark(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.img_universchat_logo),
        contentDescription = "Bubble Chat logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}

@Composable
fun TelegramLogoMark(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) = UniversLogoMark(size, modifier)

@Composable
fun SavedMessagesAvatar(
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Bookmark,
            contentDescription = "Saved Messages",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

@Composable
fun UniversCheckTicks(
    isDeliveredOrRead: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 15.dp,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = if (isDeliveredOrRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
        contentDescription = if (isDeliveredOrRead) "Delivered and read" else "Sent",
        tint = tint,
        modifier = modifier.size(size)
    )
}

@Composable
fun TelegramCheckTicks(
    isDeliveredOrRead: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 15.dp,
    modifier: Modifier = Modifier
) = UniversCheckTicks(isDeliveredOrRead, tint, size, modifier)
