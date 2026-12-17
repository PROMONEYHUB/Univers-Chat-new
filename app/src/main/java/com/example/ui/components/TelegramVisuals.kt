package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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

    // Theme: true = Dark, false = Light, null = System
    var nightModeOverride by mutableStateOf<Boolean?>(true)
        private set

    // Font size: "small" | "default" | "large"
    var fontSizeMode by mutableStateOf(FONT_SIZE_DEFAULT)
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

    suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            val night = when (prefs.getInt(KEY_NIGHT_MODE, 1)) {
                1 -> true
                0 -> false
                -1 -> null
                else -> true
            }
            LoadedPrefs(
                nightMode = night,
                fontSizeMode = prefs.getString(KEY_FONT_SIZE_MODE, FONT_SIZE_DEFAULT) ?: FONT_SIZE_DEFAULT,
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
                strangerCalls = prefs.getBoolean(KEY_STRANGER_CALLS, false)
            )
        }
        nightModeOverride = loaded.nightMode
        fontSizeMode = loaded.fontSizeMode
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
    }

    fun toggleNightMode(currentlyDark: Boolean) {
        setNightMode(!currentlyDark)
    }

    fun setNightMode(night: Boolean?) {
        nightModeOverride = night
        val stored = when (night) {
            true -> 1
            false -> 0
            null -> -1
        }
        ioScope.launch {
            prefs.edit().putInt(KEY_NIGHT_MODE, stored).apply()
        }
    }

    fun setThemeMode(mode: String) {
        val night = when (mode.lowercase()) {
            "light" -> false
            "dark" -> true
            else -> null
        }
        setNightMode(night)
    }

    fun currentThemeMode(): String = when (nightModeOverride) {
        true -> "dark"
        false -> "light"
        null -> "system"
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

    fun clearAllLocal() {
        ioScope.launch {
            prefs.edit().clear().apply()
        }
    }

    private data class LoadedPrefs(
        val nightMode: Boolean?,
        val fontSizeMode: String,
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
        val strangerCalls: Boolean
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

        private const val KEY_NIGHT_MODE = "night_mode_override"
        private const val KEY_FONT_SIZE_MODE = "font_size_mode"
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
    }
}

typealias TelegramPreferencesState = UniversPreferencesState

@Composable
fun UniversChatWallpaper(
    modifier: Modifier = Modifier
) {
    LiquidGlassMeshBackground(modifier = modifier)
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
        contentDescription = "Univers Chat logo",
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
            tint = Color.White,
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
