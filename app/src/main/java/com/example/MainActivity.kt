package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.diagnostics.DebugJankMonitor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.contacts.DeviceContactsManager
import com.example.crypto.E2eeKeyManager
import com.example.data.local.UniversDatabase
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.buildDirectConversationId
import com.example.data.repository.CallSignalingRepository
import com.example.data.repository.MessagingRepository
import com.example.notifications.FcmTokenManager
import com.example.notifications.InAppMessageBanner
import com.example.notifications.MessageNotificationCoordinator
import com.example.notifications.NotificationHelper
import com.example.notifications.RealtimeMessagingService
import com.example.presence.PresenceCoordinator
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.WhatsAppOtpClient
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.ContactsPermissionPromptDialog
import com.example.ui.components.IosInAppNotificationBanner
import com.example.ui.components.LocalHapticsEnabled
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.TelegramChatWallpaper
import com.example.ui.components.TelegramLogoMark
import com.example.ui.components.TelegramPreferencesState
import com.example.ui.components.UniversMotion
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.rememberSystemReducedMotion
import com.example.ui.profile.ProfileQrUtils
import com.example.ui.screens.CallHostOverlay
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.NotificationHealthCheckScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.TelegramDrawerContent
import com.example.ui.screens.UserProfileDetailScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.CallConnectionPhase
import com.example.ui.viewmodel.CallViewModel
import com.example.ui.viewmodel.ChatRoomViewModel
import com.example.ui.viewmodel.MainMessagingViewModel
import com.google.firebase.Firebase
import com.example.ui.components.FloatingTabBar
import com.example.ui.components.FloatingTabItem
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.TiltProtectionOverlay
import com.example.privacy.AngleLowPassFilter
import com.example.privacy.TiltApplyTo
import com.example.privacy.TiltHysteresisStateMachine
import com.example.privacy.TiltSensorMonitor
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

object Routes {
    const val CHATS = "chats"
    const val PEOPLE = "people"
    const val CALLS = "calls"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val NOTIFICATION_HEALTH = "notification_health"
    const val CHAT_ROOM = "chat_room/{conversationId}"
    const val USER_PROFILE = "user_profile/{userId}"

    fun chatRoom(conversationId: String): String = "chat_room/$conversationId"
    fun userProfile(userId: String): String = "user_profile/$userId"
}

class MainActivity : ComponentActivity() {
    private var jankMonitor: DebugJankMonitor? = null
    private var isVideoCallPipEligible: Boolean = false
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Guard against corrupted or incompatible savedInstanceState across app updates
        val safeInstanceState = runCatching {
            savedInstanceState?.apply {
                classLoader = this@MainActivity.classLoader
                size() // Proactively touch bundle to verify unmarshalling succeeds without throwing
            }
        }.getOrNull()

        try {
            super.onCreate(safeInstanceState)
        } catch (e: Throwable) {
            Log.e("MainActivity", "super.onCreate(savedInstanceState) failed; falling back to clean state", e)
            super.onCreate(null)
        }

        runCatching { enableEdgeToEdge() }
        runCatching { NotificationHelper.ensureChannels(this) }
        runCatching { handleNotificationDeepLink(intent) }

        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) {
                runCatching { TelegramPreferencesState(context) }.getOrElse { TelegramPreferencesState(context) }
            }
            LaunchedEffect(themePrefs) {
                themePrefs.loadFromDisk()
            }
            val resolvedDark = themePrefs.nightModeOverride ?: isSystemInDarkTheme()
            val resolvedOled = resolvedDark && themePrefs.oledDarkEnabled

            AppTheme(
                darkTheme = resolvedDark,
                fontScaleMultiplier = themePrefs.fontScaleMultiplier,
                accentTheme = com.example.ui.theme.UniversAccentTheme.fromKey(themePrefs.accentThemeKey),
                oledBlack = resolvedOled
            ) {
                if (BuildConfig.DEBUG) {
                    DebugCrashDialogHost()
                }

                var fatalError by remember { mutableStateOf<Throwable?>(null) }
                if (fatalError != null) {
                    FatalCrashRecoveryScreen(
                        error = fatalError!!,
                        onRestart = {
                            val restartIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                            if (restartIntent != null) startActivity(restartIntent)
                            finish()
                        },
                        onClearDataAndRestart = {
                            runCatching {
                                getSharedPreferences("univers_chat_prefs", MODE_PRIVATE).edit().clear().commit()
                            }
                            val restartIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                            if (restartIntent != null) startActivity(restartIntent)
                            finish()
                        }
                    )
                } else {
                    PulseChatApp(
                        themePrefs = themePrefs,
                        isDark = resolvedDark,
                        isInPipMode = isInPipModeState,
                        onFatalError = { fatalError = it }
                    )
                }
            }
        }

        if (BuildConfig.DEBUG) {
            jankMonitor = DebugJankMonitor.attach(window)
        }
    }

    override fun onResume() {
        super.onResume()
        if (BuildConfig.DEBUG) {
            jankMonitor?.setTrackingEnabled(true)
        }
    }

    override fun onPause() {
        if (BuildConfig.DEBUG) {
            jankMonitor?.setTrackingEnabled(false)
        }
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { handleNotificationDeepLink(intent) }
    }

    fun updateVideoCallPipEligibility(eligible: Boolean) {
        isVideoCallPipEligible = eligible
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            runCatching {
                setPictureInPictureParams(buildVideoCallPipParams(autoEnter = eligible))
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            isVideoCallPipEligible &&
            !isInPictureInPictureMode &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            runCatching {
                enterPictureInPictureMode(buildVideoCallPipParams(autoEnter = true))
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun buildVideoCallPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(9, 16))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
        }
        return builder.build()
    }

    private fun handleNotificationDeepLink(intent: Intent?) {
        if (intent == null) return
        val extras = runCatching { intent.extras }.getOrNull()

        // Support direct extras as well as generic {screen, id} FCM data payload
        val screen = runCatching { intent.getStringExtra("screen") ?: extras?.getString("screen") }.getOrNull()
        val dataId = runCatching { intent.getStringExtra("id") ?: extras?.getString("id") }.getOrNull()

        val convId = runCatching {
            intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)
                ?: extras?.getString("conversationId")
                ?: extras?.getString("convId")
                ?: if (screen == "chat" || screen == "conversation" || screen == "messages") dataId else null
        }.getOrNull()

        if (!convId.isNullOrBlank()) {
            MessageNotificationCoordinator.emitDeepLinkConversation(convId)
        }

        val joinedUserId = runCatching {
            intent.getStringExtra(NotificationHelper.EXTRA_JOINED_USER_ID)
                ?: extras?.getString("userId")
                ?: if (screen == "profile" || screen == "user") dataId else null
        }.getOrNull()

        if (!joinedUserId.isNullOrBlank()) {
            MessageNotificationCoordinator.emitDeepLinkUser(joinedUserId)
        }

        val callId = runCatching {
            intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID)
                ?: extras?.getString("callId")
                ?: if (screen == "call") dataId else null
        }.getOrNull()

        val action = intent.action
        if (action == NotificationHelper.ACTION_ACCEPT_CALL && !callId.isNullOrBlank()) {
            MessageNotificationCoordinator.emitPendingCallAccept(callId)
        }

        val uriHandle = runCatching {
            ProfileQrUtils.parseHandleFromUriOrQr(intent.data?.toString())
        }.getOrNull()
        if (!uriHandle.isNullOrBlank()) {
            MessageNotificationCoordinator.emitDeepLinkHandle(uriHandle)
        }
    }
}

@Composable
fun FatalCrashRecoveryScreen(
    error: Throwable,
    onRestart: () -> Unit,
    onClearDataAndRestart: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF000000)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TelegramLogoMark(size = 72.dp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Bubble Chat",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "The application encountered a recoverable startup issue.",
                color = Color(0xFFA0A0A0),
                fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            androidx.compose.material3.Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            ) {
                Text("Restart Application", color = Color.Black, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = onClearDataAndRestart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear Local Cache & Restart", color = Color(0xFFD0D0D0))
            }
        }
    }
}

@Composable
fun PulseChatApp(
    themePrefs: TelegramPreferencesState? = null,
    isDark: Boolean = isSystemInDarkTheme(),
    isInPipMode: Boolean = false,
    onFatalError: (Throwable) -> Unit = {}
) {
    val context = LocalContext.current
    val resolvedPrefs = themePrefs ?: remember(context) {
        runCatching { TelegramPreferencesState(context) }.getOrElse { TelegramPreferencesState(context) }
    }
    val auth = remember {
        runCatching {
            FirebaseBootstrap.auth(context)
        }.getOrNull()
    }
    val authFlow = remember(auth) {
        auth?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf(null)
    }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth?.currentUser)
    val user = currentUser
    val isReduceMotion = rememberSystemReducedMotion()
    val view = LocalView.current
    LaunchedEffect(user == null, view) {
        if (BuildConfig.DEBUG && user == null) {
            DebugJankMonitor.setScreenState(view, "AuthScreen")
        }
    }
    var hadSignedOutState by remember { mutableStateOf(user == null) }
    var showSignInWaveReveal by remember { mutableStateOf(false) }
    LaunchedEffect(user == null) {
        if (user == null) {
            hadSignedOutState = true
            showSignInWaveReveal = false
        } else if (hadSignedOutState) {
            hadSignedOutState = false
            showSignInWaveReveal = true
        }
    }
    CompositionLocalProvider(
        LocalReduceMotion provides (isReduceMotion || resolvedPrefs.reduceMotionEnabled),
        LocalHapticsEnabled provides resolvedPrefs.hapticsEnabled
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (user == null) {
                LaunchedEffect(Unit) {
                    runCatching { MessageNotificationCoordinator.stopObserving() }
                }
                AuthScreen(onAuthSuccess = {})
            } else {
                key(user.uid) {
                    AuthenticatedShell(
                        currentUserId = user.uid,
                        themePrefs = resolvedPrefs,
                        isDark = isDark,
                        isInPipMode = isInPipMode
                    )
                }
            }

            if (showSignInWaveReveal) {
                com.example.ui.components.BubbleWaveTransitionOverlay(
                    visible = true,
                    showBrandOrb = true,
                    onFinished = { showSignInWaveReveal = false }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    themePrefs: TelegramPreferencesState,
    isDark: Boolean,
    isInPipMode: Boolean
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val mainViewModel: MainMessagingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseBootstrap.firestore(app)
                val localDb = UniversDatabase.getInstance(app)
                val auth = FirebaseBootstrap.auth(app)
                MainMessagingViewModel(
                    repository = MessagingRepository(db = db, auth = auth, localDb = localDb),
                    currentUserId = currentUserId,
                    callSignalingRepository = CallSignalingRepository(db = db, auth = auth),
                    applicationContext = app.applicationContext
                )
            }
        }
    )

    val callViewModel: CallViewModel = viewModel(
        key = "call_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseBootstrap.firestore(app)
                val auth = FirebaseBootstrap.auth(app)
                CallViewModel(app, CallSignalingRepository(db = db, auth = auth), currentUserId)
            }
        }
    )

    LaunchedEffect(currentUserId) {
        mainViewModel.ensureSessionActive()
    }

    val currentUserProfile by mainViewModel.currentUserProfile.collectAsStateWithLifecycle()
    val currentUserAvatars by mainViewModel.currentUserAvatars.collectAsStateWithLifecycle()
    val hasLoadedProfile by mainViewModel.hasLoadedProfile.collectAsStateWithLifecycle()
    val privateUser by mainViewModel.privateUser.collectAsStateWithLifecycle()
    val blockedUserIds by mainViewModel.blockedUserIds.collectAsStateWithLifecycle()
    val callHistory by mainViewModel.callHistory.collectAsStateWithLifecycle()
    val conversationsState by mainViewModel.conversationsState.collectAsStateWithLifecycle()
    val peopleState by mainViewModel.peopleState.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by mainViewModel.chatFilter.collectAsStateWithLifecycle()
    val peopleSearchQuery by mainViewModel.peopleSearchQuery.collectAsStateWithLifecycle()
    val actionMessage by mainViewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by mainViewModel.isBusy.collectAsStateWithLifecycle()
    val isUploadingPhoto by mainViewModel.isUploadingPhoto.collectAsStateWithLifecycle()
    val serverMatchedContactIds by mainViewModel.matchedContactUserIds.collectAsStateWithLifecycle()
    val localContactNamesByHash by mainViewModel.localContactNamesByHash.collectAsStateWithLifecycle()
    val isSyncingContacts by mainViewModel.isSyncingContacts.collectAsStateWithLifecycle()
    val usernameCheckState by mainViewModel.usernameCheckState.collectAsStateWithLifecycle()
    val usernameCooldownDays by mainViewModel.usernameCooldownDays.collectAsStateWithLifecycle()
    val incomingCall by callViewModel.incomingCall.collectAsStateWithLifecycle()
    val callState by callViewModel.callState.collectAsStateWithLifecycle()
    val callNotice by callViewModel.callNotice.collectAsStateWithLifecycle()

    LaunchedEffect(blockedUserIds) {
        callViewModel.updateBlockedUserIds(blockedUserIds)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val notificationsEnabled = privateUser?.notificationsEnabled ?: true
    var hasNotificationPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val requestNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || NotificationHelper.hasNotificationPermission(context)
    }
    var requestedNotificationOnce by rememberSaveable(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(currentUserId) {
        withContext(Dispatchers.IO) {
            FcmTokenManager.setSigningOut(false)
        }
        NotificationHelper.ensureChannels(context)
        if (currentUserId.isNotBlank()) {
            FcmTokenManager.syncDeviceToken(context, currentUserId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission &&
            !requestedNotificationOnce
        ) {
            requestedNotificationOnce = true
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(currentUserId, notificationsEnabled, hasNotificationPermission) {
        RealtimeMessagingService.syncServiceState(
            context = context,
            shouldRun = false
        )
    }

    var hasContactsPermission by remember {
        mutableStateOf(DeviceContactsManager.hasContactsPermission(context))
    }
    var showContactsPromptDialog by rememberSaveable(currentUserId) { mutableStateOf(false) }
    val requestContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted || DeviceContactsManager.hasContactsPermission(context)
        if (hasContactsPermission) {
            mainViewModel.syncDeviceContacts(context, showFeedback = true)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    "Contacts access skipped — you can sync anytime in Contacts or add by phone number."
                )
            }
        }
    }
    val triggerContactsSyncFlow: () -> Unit = {
        if (DeviceContactsManager.hasContactsPermission(context)) {
            hasContactsPermission = true
            mainViewModel.syncDeviceContacts(context, showFeedback = true)
        } else {
            showContactsPromptDialog = true
        }
    }

    val needsProfileSetup = hasLoadedProfile && (
        currentUserProfile?.displayName?.trim().isNullOrEmpty() ||
            currentUserProfile?.handle?.trim().isNullOrEmpty()
        )

    LaunchedEffect(currentUserId, hasContactsPermission, needsProfileSetup) {
        if (needsProfileSetup) return@LaunchedEffect
        if (hasContactsPermission) {
            mainViewModel.syncDeviceContacts(context, showFeedback = false)
        } else {
            val hasSeen = withContext(Dispatchers.IO) {
                DeviceContactsManager.hasSeenContactsPrompt(context, currentUserId)
            }
            if (!hasSeen) {
                delay(1100L)
                withContext(Dispatchers.IO) {
                    DeviceContactsManager.markContactsPromptSeen(context, currentUserId)
                }
                showContactsPromptDialog = true
            }
        }
    }

    val presenceCoordinator = remember(context, currentUserId) {
        val app = context.applicationContext
        val db = FirebaseBootstrap.firestore(app)
        val auth = FirebaseBootstrap.auth(app)
        val repo = MessagingRepository(db = db, auth = auth, localDb = UniversDatabase.getInstance(app))
        PresenceCoordinator(app, repo)
    }

    DisposableEffect(lifecycleOwner, presenceCoordinator, callViewModel, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    presenceCoordinator.onAppForeground()
                    MessageNotificationCoordinator.setAppForegroundState(true)
                    if (currentUserId.isNotBlank()) {
                        MessageNotificationCoordinator.startObservingForUser(
                            context = context,
                            userId = currentUserId,
                            observeConversationsDirectly = false
                        )
                        callViewModel.startIncomingCallListener()
                    }
                    hasNotificationPermission = NotificationHelper.hasNotificationPermission(context)
                    hasContactsPermission = DeviceContactsManager.hasContactsPermission(context)
                }
                Lifecycle.Event.ON_STOP -> {
                    presenceCoordinator.onAppBackground()
                    MessageNotificationCoordinator.setAppForegroundState(false)
                    MessageNotificationCoordinator.stopObserving()
                    callViewModel.stopIncomingCallListener()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            MessageNotificationCoordinator.stopObserving()
            callViewModel.stopIncomingCallListener()
            presenceCoordinator.unregister()
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearActionMessage()
        }
    }

    LaunchedEffect(callNotice) {
        val notice = callNotice
        if (notice != null) {
            snackbarHostState.showSnackbar(notice)
            callViewModel.clearCallNotice()
        }
    }

    var pendingCallAction by remember { mutableStateOf<PendingCallAction?>(null) }
    var callPermissionMessage by remember { mutableStateOf<String?>(null) }

    val executePendingCall: (PendingCallAction) -> Unit = { action ->
        when (action) {
            is PendingCallAction.Outgoing -> {
                val profile = currentUserProfile
                if (profile == null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Syncing your profile, please try again in a moment.")
                    }
                } else {
                    callViewModel.startOutgoingCall(
                        callerProfile = profile,
                        target = action.target,
                        isVideoCall = action.isVideoCall
                    )
                }
            }
            is PendingCallAction.Accept -> {
                callViewModel.acceptIncomingCall(action.session)
            }
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val action = pendingCallAction ?: return@rememberLauncherForActivityResult
        pendingCallAction = null
        val allGranted = results.values.all { it }
        if (allGranted) {
            executePendingCall(action)
        } else {
            callPermissionMessage = if (action.needsCamera) {
                "Camera and microphone permissions are required for video calls."
            } else {
                "Microphone permission is required for voice calls."
            }
        }
    }

    val launchWithCallPermissions: (PendingCallAction) -> Unit = { action ->
        val required = if (action.needsCamera) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = required.filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            executePendingCall(action)
        } else {
            pendingCallAction = action
            callPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    val pendingCallAcceptId by MessageNotificationCoordinator.pendingCallAcceptId.collectAsStateWithLifecycle()
    LaunchedEffect(pendingCallAcceptId) {
        val cid = pendingCallAcceptId
        if (!cid.isNullOrBlank()) {
            MessageNotificationCoordinator.consumePendingCallAccept()
            val session = callViewModel.fetchIncomingCallSession(cid)
            if (session != null) {
                launchWithCallPermissions(PendingCallAction.Accept(session))
            }
        }
    }

    var activeBanner by remember { mutableStateOf<InAppMessageBanner?>(null) }
    LaunchedEffect(currentUserId) {
        MessageNotificationCoordinator.inAppBanners.collect { banner ->
            activeBanner = banner
        }
    }
    LaunchedEffect(activeBanner) {
        if (activeBanner != null) {
            delay(4500L)
            activeBanner = null
        }
    }
    val performSignOut: () -> Unit = {
        callViewModel.hangUp()
        callViewModel.stopIncomingCallListener()
        MessageNotificationCoordinator.stopObserving()
        NotificationHelper.syncPrivacySnapshot(context, true, emptySet())
        WhatsAppOtpClient.clearSavedSessionJwt(context)
        presenceCoordinator.onUserSignOut {
            signOut(
                scope = coroutineScope,
                firebaseAuth = FirebaseBootstrap.auth(context.applicationContext),
                beforeSignOut = {
                    mainViewModel.setOnlineStatusSuspend(false)
                    FcmTokenManager.removeDeviceToken(context, currentUserId)
                    mainViewModel.prepareForSignOut()
                }
            )
        }
    }

    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val (connectedUserIds, totalUnread) = remember(allConversations, currentUserId, blockedUserIds) {
        val partnerIds = HashSet<String>(allConversations.size)
        var unreadSum = 0L
        for (conv in allConversations) {
            unreadSum += conv.unreadCountFor(currentUserId)
            for (uid in conv.members.orEmpty()) {
                if (uid.isNotBlank() && uid != currentUserId && uid !in blockedUserIds) {
                    partnerIds.add(uid)
                }
            }
        }
        partnerIds.toSet() to unreadSum
    }
    val allPeople = (peopleState as? UiState.Success)?.data.orEmpty()
    val appOutboxDispatcher = remember(currentUserId) {
        val app = context.applicationContext
        com.example.data.repository.AppOutboxDispatcher(
            context = app,
            currentUserId = currentUserId,
            repository = MessagingRepository(
                db = FirebaseBootstrap.firestore(app),
                auth = FirebaseBootstrap.auth(app),
                localDb = UniversDatabase.getInstance(app)
            )
        )
    }
    DisposableEffect(appOutboxDispatcher) {
        appOutboxDispatcher.start()
        onDispose { appOutboxDispatcher.stop() }
    }
    LaunchedEffect(allConversations, allPeople, currentUserProfile, appOutboxDispatcher) {
        appOutboxDispatcher.updateContext(
            conversations = allConversations,
            people = allPeople,
            senderProfile = currentUserProfile
        )
    }
    val outboxStatus by appOutboxDispatcher.status.collectAsStateWithLifecycle()
    val matchedContactUserIds = remember(serverMatchedContactIds, currentUserId, blockedUserIds) {
        serverMatchedContactIds
            .filter { it.isNotBlank() && it != currentUserId && it !in blockedUserIds }
            .toSet()
    }
    val readReceiptsEnabled = privateUser?.readReceiptsEnabled ?: true
    val pendingDeepLinkId by MessageNotificationCoordinator.pendingDeepLinkConversationId.collectAsStateWithLifecycle()
    val pendingDeepLinkUserId by MessageNotificationCoordinator.pendingDeepLinkUserId.collectAsStateWithLifecycle()
    val pendingDeepLinkHandle by MessageNotificationCoordinator.pendingDeepLinkHandle.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var expandedSelectedChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedViewingUserId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedShowNotifications by rememberSaveable { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(Routes.CHATS) }
    var newChatTrigger by remember { mutableIntStateOf(0) }
    var newGroupTrigger by remember { mutableIntStateOf(0) }
    var callHistoryTrigger by remember { mutableIntStateOf(0) }

    var isAppResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isTiltSettingsOpen by remember { mutableStateOf(false) }
    var isExpandedLayoutForTilt by remember { mutableStateOf(false) }
    var isTiltOverlayVisible by remember { mutableStateOf(false) }
    var isLockedChatsFolderOpen by remember { mutableStateOf(false) }
    var lastBackgroundedAtMs by remember { mutableLongStateOf(0L) }
    var isAppLocked by remember(context) {
        val prefs = context.getSharedPreferences(
            com.example.ui.components.UniversPreferencesState.PREFS_NAME,
            android.content.Context.MODE_PRIVATE
        )
        val enabled = prefs.getBoolean("app_lock_enabled", false)
        mutableStateOf(enabled && com.example.privacy.DeviceLockAuthenticator.isDeviceSecure(context))
    }
    var appLockError by remember { mutableStateOf<String?>(null) }
    var appLockPhase by remember { mutableStateOf(com.example.ui.components.BubbleUnlockPhase.IDLE) }
    var activeUnlockCancelSignal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    val isReduceMotionForLock = com.example.ui.components.useReduceMotion()
    val tiltSensorMonitor = remember(context) { TiltSensorMonitor(context) }
    val tiltAngleFilter = remember { AngleLowPassFilter() }
    val tiltHysteresis = remember { TiltHysteresisStateMachine() }

    val cancelAppUnlock: () -> Unit = {
        runCatching { activeUnlockCancelSignal?.cancel() }
        activeUnlockCancelSignal = null
        appLockPhase = com.example.ui.components.BubbleUnlockPhase.IDLE
    }

    val triggerAppUnlock: () -> Unit = {
        if (appLockPhase == com.example.ui.components.BubbleUnlockPhase.IDLE) {
            appLockError = null
            val signal = android.os.CancellationSignal()
            activeUnlockCancelSignal = signal
            appLockPhase = com.example.ui.components.BubbleUnlockPhase.SCANNING
            com.example.privacy.DeviceLockAuthenticator.authenticate(
                context = context,
                title = "Unlock Bubble Chat",
                subtitle = "Verify your identity to continue",
                cancellationSignal = signal
            ) { result ->
                activeUnlockCancelSignal = null
                when (result) {
                    com.example.privacy.DeviceLockAuthResult.Success -> {
                        appLockError = null
                        if (isReduceMotionForLock) {
                            appLockPhase = com.example.ui.components.BubbleUnlockPhase.WAVE_REVEAL
                        } else {
                            coroutineScope.launch {
                                appLockPhase = com.example.ui.components.BubbleUnlockPhase.PROCESSING
                                kotlinx.coroutines.delay(com.example.ui.components.BubbleUnlockTimings.PROCESSING_MS)
                                appLockPhase = com.example.ui.components.BubbleUnlockPhase.UNLOCKED
                                kotlinx.coroutines.delay(com.example.ui.components.BubbleUnlockTimings.UNLOCKED_MS)
                                appLockPhase = com.example.ui.components.BubbleUnlockPhase.WAVE_REVEAL
                            }
                        }
                    }
                    com.example.privacy.DeviceLockAuthResult.UnavailableNoLockScreen -> {
                        appLockPhase = com.example.ui.components.BubbleUnlockPhase.IDLE
                        isAppLocked = false
                        themePrefs.updateAppLockEnabled(false)
                    }
                    com.example.privacy.DeviceLockAuthResult.Cancelled -> {
                        appLockPhase = com.example.ui.components.BubbleUnlockPhase.IDLE
                    }
                    is com.example.privacy.DeviceLockAuthResult.Error -> {
                        appLockPhase = com.example.ui.components.BubbleUnlockPhase.IDLE
                        appLockError = result.message
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    if (com.example.privacy.shouldRelockApp(
                            appLockEnabled = themePrefs.appLockEnabled,
                            isDeviceSecure = com.example.privacy.DeviceLockAuthenticator.isDeviceSecure(context),
                            lastBackgroundedAtMs = lastBackgroundedAtMs,
                            nowMs = System.currentTimeMillis(),
                            timeout = themePrefs.appLockTimeout
                        ) && lastBackgroundedAtMs > 0L
                    ) {
                        isAppLocked = true
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppResumed = false
                    lastBackgroundedAtMs = System.currentTimeMillis()
                    isLockedChatsFolderOpen = false
                    val selId = expandedSelectedChatId
                    if (selId != null && selId in themePrefs.hiddenConversationIds) {
                        expandedSelectedChatId = null
                    }
                    tiltSensorMonitor.stop()
                    tiltAngleFilter.reset()
                    tiltHysteresis.reset()
                    isTiltOverlayVisible = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tiltSensorMonitor.stop()
        }
    }

    val isCallActiveOrIncoming = incomingCall != null ||
        isInPipMode ||
        (callState.phase != CallConnectionPhase.IDLE &&
            callState.phase != CallConnectionPhase.ENDED &&
            !callState.isMinimized)
    val isChatScreenVisibleForTilt = if (isExpandedLayoutForTilt) {
        activeTab == Routes.CHATS
    } else {
        currentRoute == Routes.CHATS || currentRoute == Routes.CHAT_ROOM
    }
    val activeConversationIdForTilt = if (isExpandedLayoutForTilt) {
        if (activeTab == Routes.CHATS) expandedSelectedChatId else null
    } else if (currentRoute == Routes.CHAT_ROOM) {
        backStackEntry?.arguments?.getString("conversationId")
    } else {
        null
    }
    val isHiddenChatVisibleForTilt = isLockedChatsFolderOpen ||
        (activeConversationIdForTilt != null && activeConversationIdForTilt in themePrefs.hiddenConversationIds)
    val isTiltProtectedScreenVisible = !needsProfileSetup &&
        !isTiltSettingsOpen &&
        !isCallActiveOrIncoming &&
        when (themePrefs.tiltProtectionApplyTo) {
            TiltApplyTo.ALL_CHATS -> isChatScreenVisibleForTilt
            TiltApplyTo.HIDDEN_CHATS -> isHiddenChatVisibleForTilt
            TiltApplyTo.WHOLE_APP -> true
        }
    val shouldRunTiltMonitor = isAppResumed &&
        themePrefs.tiltProtectionEnabled &&
        themePrefs.tiltBaselineVector != null &&
        tiltSensorMonitor.isAvailable &&
        isTiltProtectedScreenVisible

    DisposableEffect(
        shouldRunTiltMonitor,
        themePrefs.tiltBaselineVector,
        themePrefs.tiltProtectionSensitivity
    ) {
        val baseline = themePrefs.tiltBaselineVector
        if (!shouldRunTiltMonitor || baseline == null) {
            tiltSensorMonitor.stop()
            tiltAngleFilter.reset()
            tiltHysteresis.reset()
            isTiltOverlayVisible = false
            return@DisposableEffect onDispose {}
        }

        tiltAngleFilter.reset()
        tiltHysteresis.reset()
        val threshold = themePrefs.tiltProtectionSensitivity.thresholdDegrees
        tiltSensorMonitor.start { vector ->
            val rawAngle = vector.tiltAngleDegrees(baseline)
            val smoothed = tiltAngleFilter.filter(rawAngle)
            isTiltOverlayVisible = tiltHysteresis.update(
                angleDegrees = smoothed,
                thresholdDegrees = threshold,
                nowMs = SystemClock.elapsedRealtime()
            )
        }
        onDispose {
            tiltSensorMonitor.stop()
            tiltAngleFilter.reset()
            tiltHysteresis.reset()
            isTiltOverlayVisible = false
        }
    }

    val glassTokens = LocalGlassTokens.current
    val hostView = LocalView.current
    val jankScreenName = when {
        callState.phase != CallConnectionPhase.IDLE && !callState.isMinimized -> "CallOverlayScreen"
        incomingCall != null -> "IncomingCallOverlay"
        needsProfileSetup -> "ProfileSetupScreen"
        currentRoute != null -> currentRoute
        else -> activeTab
    }
    LaunchedEffect(jankScreenName, hostView) {
        if (BuildConfig.DEBUG) {
            DebugJankMonitor.setScreenState(hostView, jankScreenName)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalGlassTokens.current.canvasBase)
    ) {
        if (needsProfileSetup) {
            ProfileSetupScreen(
                isBusy = isBusy,
                initialDisplayName = currentUserProfile?.displayName.orEmpty().trim().take(60),
                initialHandle = currentUserProfile?.handle.orEmpty().trim().lowercase(),
                usernameCheckState = usernameCheckState,
                errorMessage = actionMessage?.takeUnless { it == "Profile updated" },
                onUsernameChange = mainViewModel::onUsernameCheckChanged,
                onSubmitProfile = { cleanName, cleanHandle ->
                    val existing = currentUserProfile
                    mainViewModel.saveProfile(
                        displayName = cleanName,
                        handle = cleanHandle,
                        bio = existing?.bio ?: "Hey there! I'm on Bubble Chat.",
                        statusVibe = existing?.statusVibe ?: "Available",
                        isOnline = existing?.isOnline ?: true,
                        isDiscoverable = existing?.isDiscoverable ?: true
                    )
                },
                onSignOut = performSignOut
            )
        } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp
            val isMedium = maxWidth >= 600.dp && !isExpanded
            LaunchedEffect(isExpanded) {
                isExpandedLayoutForTilt = isExpanded
            }

            val currentVisibleConversationId = if (isExpanded) {
                if (activeTab == Routes.CHATS) expandedSelectedChatId else null
            } else if (currentRoute == Routes.CHAT_ROOM) {
                backStackEntry?.arguments?.getString("conversationId")
            } else {
                null
            }
            LaunchedEffect(currentVisibleConversationId) {
                MessageNotificationCoordinator.setActiveConversationId(currentVisibleConversationId)
                if (!currentVisibleConversationId.isNullOrBlank()) {
                    NotificationHelper.cancelConversationNotification(context, currentVisibleConversationId)
                }
            }

            if (isExpanded) {
                LaunchedEffect(pendingDeepLinkId) {
                    val targetId = pendingDeepLinkId
                    if (!targetId.isNullOrBlank()) {
                        expandedSelectedChatId = targetId
                        activeTab = Routes.CHATS
                        MessageNotificationCoordinator.consumeDeepLinkConversation()
                    }
                }
                LaunchedEffect(pendingDeepLinkUserId) {
                    val targetUserId = pendingDeepLinkUserId
                    if (!targetUserId.isNullOrBlank()) {
                        expandedViewingUserId = targetUserId
                        activeTab = Routes.PEOPLE
                        MessageNotificationCoordinator.consumeDeepLinkUser()
                    }
                }
                LaunchedEffect(pendingDeepLinkHandle) {
                    val targetHandle = pendingDeepLinkHandle
                    if (!targetHandle.isNullOrBlank()) {
                        MessageNotificationCoordinator.consumeDeepLinkHandle()
                        mainViewModel.resolveHandleToUid(targetHandle) { uid, err ->
                            if (uid == currentUserId) {
                                expandedViewingUserId = null
                                activeTab = Routes.PROFILE
                            } else if (!uid.isNullOrBlank()) {
                                expandedViewingUserId = uid
                                activeTab = Routes.PEOPLE
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(err ?: "User @$targetHandle not found")
                                }
                            }
                        }
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        PulseNavigationRail(
                            selectedRoute = activeTab,
                            totalUnread = totalUnread,
                            isDark = isDark,
                            onToggleNightMode = { themePrefs.toggleNightMode(isDark) },
                            onSelectRoute = {
                                expandedViewingUserId = null
                                expandedShowNotifications = false
                                activeTab = it
                            }
                        )
                        VerticalDivider(color = glassTokens.borderMid.copy(alpha = 0.35f))

                    val viewingUserId = expandedViewingUserId
                    if (viewingUserId != null) {
                        val viewedProfile = remember(viewingUserId, allPeople, allConversations, currentUserProfile) {
                            resolveTargetUserProfile(viewingUserId, allPeople, allConversations, currentUserProfile)
                        }
                        UserProfileDetailScreen(
                            profile = viewedProfile,
                            targetUserId = viewingUserId,
                            isBlocked = viewingUserId in blockedUserIds,
                            onBack = { expandedViewingUserId = null },
                            onStartChat = { person ->
                                expandedViewingUserId = null
                                mainViewModel.startDirectChat(person) { convId ->
                                    expandedSelectedChatId = convId
                                    activeTab = Routes.CHATS
                                }
                            },
                            onVoiceCall = { person ->
                                val pid = person.userId.orEmpty()
                                if (pid.isNotBlank()) {
                                    launchWithCallPermissions(
                                        PendingCallAction.Outgoing(
                                            target = CallTarget(
                                                userId = pid,
                                                displayName = person.displayName.orEmpty(),
                                                photoUrl = person.photoUrl.orEmpty(),
                                                conversationId = buildDirectConversationId(currentUserId, pid)
                                            ),
                                            isVideoCall = false
                                        )
                                    )
                                }
                            },
                            onVideoCall = { person ->
                                val pid = person.userId.orEmpty()
                                if (pid.isNotBlank()) {
                                    launchWithCallPermissions(
                                        PendingCallAction.Outgoing(
                                            target = CallTarget(
                                                userId = pid,
                                                displayName = person.displayName.orEmpty(),
                                                photoUrl = person.photoUrl.orEmpty(),
                                                conversationId = buildDirectConversationId(currentUserId, pid)
                                            ),
                                            isVideoCall = true
                                        )
                                    )
                                }
                            },
                            onToggleBlock = { person ->
                                val pid = person.userId.orEmpty()
                                if (pid.isNotBlank()) {
                                    mainViewModel.setUserBlocked(pid, pid !in blockedUserIds)
                                }
                            },
                            onFetchFreshSnapshot = mainViewModel::loadPublicUserSnapshot,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    } else if (expandedShowNotifications) {
                        NotificationsScreen(
                            currentUserId = currentUserId,
                            conversations = allConversations,
                            people = allPeople,
                            callHistory = callHistory,
                            blockedUserIds = blockedUserIds,
                            notificationsEnabled = notificationsEnabled,
                            hasPhoneNotificationPermission = hasNotificationPermission,
                            inAppBannersEnabled = themePrefs.inAppBannersEnabled,
                            showMessagePreviews = themePrefs.showMessagePreviews,
                            vibrateEnabled = themePrefs.vibrateEnabled,
                            onBack = { expandedShowNotifications = false },
                            onOpenConversation = { convId ->
                                expandedShowNotifications = false
                                expandedSelectedChatId = convId
                                activeTab = Routes.CHATS
                            },
                            onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                            onMarkAllRead = mainViewModel::markAllConversationsRead,
                            onCallBack = { target, isVideo ->
                                launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                            },
                            onToggleNotificationsEnabled = { enabled ->
                                if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                mainViewModel.updatePrivacyPreferences(readReceiptsEnabled, enabled)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onToggleInAppBanners = themePrefs::updateInAppBanners,
                            onToggleShowMessagePreviews = themePrefs::updateShowMessagePreviews,
                            onToggleVibrate = themePrefs::updateVibrate,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    } else if (activeTab == Routes.CHATS) {
                        Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                            ChatsScreen(
                                currentUserId = currentUserId,
                                currentUserProfile = currentUserProfile,
                                conversationsState = conversationsState,
                                peopleState = peopleState,
                                searchQuery = searchQuery,
                                selectedFilter = chatFilter,
                                selectedConversationId = expandedSelectedChatId,
                                onSearchQueryChange = mainViewModel::updateSearchQuery,
                                onSelectFilter = mainViewModel::selectChatFilter,
                                onOpenConversation = { expandedSelectedChatId = it },
                                onStartDirectChat = { person ->
                                    mainViewModel.startDirectChat(person) { expandedSelectedChatId = it }
                                },
                                onCreateGroupChat = { title, topic, photoUrl, members ->
                                    mainViewModel.createGroupChat(title, topic, members, photoUrl) { expandedSelectedChatId = it }
                                },
                                onDeleteConversation = { conversation, nextAdminUserId, onResult ->
                                    if (expandedSelectedChatId == conversation.id) {
                                        expandedSelectedChatId = null
                                    }
                                    mainViewModel.deleteOrLeaveConversation(conversation, nextAdminUserId, onResult)
                                },
                                onProfileClick = { activeTab = Routes.PROFILE },
                                onOpenNotifications = { expandedShowNotifications = true },
                                blockedUserIds = blockedUserIds,
                                matchedContactUserIds = matchedContactUserIds,
                                localContactNamesByHash = localContactNamesByHash,
                                strictContactPrivacy = themePrefs.strictContactPrivacy,
                                callHistory = callHistory,
                                onTogglePinConversation = mainViewModel::togglePinConversation,
                                onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                                onToggleMarkUnread = mainViewModel::toggleMarkUnread,
                                onStartCall = { target, isVideo ->
                                    launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                },
                                externalNewChatTrigger = newChatTrigger,
                                externalNewGroupTrigger = newGroupTrigger,
                                externalCallHistoryTrigger = callHistoryTrigger,
                                chatDrafts = themePrefs.chatDrafts,
                                onLookupPhone = mainViewModel::lookupUserByPhone,
                                onLookupUsername = mainViewModel::lookupUserByUsername,
                                onRetry = mainViewModel::retryConversations,
                                hiddenConversationIds = themePrefs.hiddenConversationIds,
                                chatPreviewHiddenIds = themePrefs.chatPreviewHiddenIds,
                                globalShowMessagePreviews = themePrefs.showMessagePreviews,
                                onToggleHideConversation = { conv, hide ->
                                    val cid = conv.id.orEmpty()
                                    if (cid.isNotBlank()) {
                                        themePrefs.setConversationHidden(cid, hide)
                                        if (hide && expandedSelectedChatId == cid) {
                                            expandedSelectedChatId = null
                                        }
                                    }
                                },
                                onLockedFolderOpenChanged = { isLockedChatsFolderOpen = it },
                                pendingOutboxCount = outboxStatus.pendingCount,
                                isFlushingOutbox = outboxStatus.isFlushing,
                                isOutboxOnline = outboxStatus.isOnline,
                                onFlushOutbox = appOutboxDispatcher::refreshAndFlush
                            )
                        }
                        VerticalDivider(color = glassTokens.borderMid.copy(alpha = 0.35f))
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val selectedId = expandedSelectedChatId
                            if (selectedId != null) {
                                key(selectedId) {
                                    val chatRoomVm: ChatRoomViewModel = viewModel(
                                        key = "${currentUserId}_$selectedId",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseBootstrap.firestore(app)
                                                val localDb = UniversDatabase.getInstance(app)
                                                val initialConv = allConversations.firstOrNull { it.id == selectedId }
                                                ChatRoomViewModel(
                                                    repository = MessagingRepository(
                                                        db = db,
                                                        auth = FirebaseBootstrap.auth(app),
                                                        localDb = localDb
                                                    ),
                                                    conversationId = selectedId,
                                                    currentUserId = currentUserId,
                                                    applicationContext = app.applicationContext,
                                                    initialConversation = initialConv
                                                )
                                            }
                                        }
                                    )
                                    ChatRoomScreen(
                                        viewModel = chatRoomVm,
                                        currentUserProfile = currentUserProfile,
                                        allPeople = allPeople,
                                        readReceiptsEnabled = readReceiptsEnabled,
                                        showBackButton = false,
                                        onBack = { expandedSelectedChatId = null },
                                        onStartCall = { target, isVideo ->
                                            launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                        },
                                        allConversations = allConversations,
                                        blockedUserIds = blockedUserIds,
                                        onTogglePinConversation = mainViewModel::togglePinConversation,
                                        onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                                        showNotificationPreview = themePrefs.isChatNotificationPreviewEnabled(selectedId),
                                        onToggleNotificationPreview = { show ->
                                            themePrefs.setChatNotificationPreviewEnabled(selectedId, show)
                                        },
                                        isConversationHidden = themePrefs.isConversationHidden(selectedId),
                                        onToggleHideConversation = { hidden ->
                                            themePrefs.setConversationHidden(selectedId, hidden)
                                        },
                                        voicePlaybackSpeed = themePrefs.voicePlaybackSpeed,
                                        onVoicePlaybackSpeedChanged = themePrefs::updateVoicePlaybackSpeed,
                                        onToggleBlockUser = mainViewModel::setUserBlocked,
                                        onOpenUserProfile = { targetUid -> expandedViewingUserId = targetUid },
                                        linkPreviewsEnabled = themePrefs.linkPreviewsEnabled,
                                        enterKeySends = themePrefs.enterKeySends,
                                        typingIndicatorEnabled = themePrefs.typingIndicatorEnabled,
                                        initialDraftText = themePrefs.draftFor(selectedId),
                                        onDraftTextChanged = { themePrefs.updateDraft(selectedId, it) },
                                        chatWallpaper = themePrefs.wallpaperFor(selectedId),
                                        onChatWallpaperChanged = { wp -> themePrefs.setChatWallpaper(selectedId, wp) }
                                    )
                                }
                            } else {
                                EmptyExpandedChatPane()
                            }
                        }
                    } else if (activeTab == Routes.PEOPLE) {
                        PeopleScreen(
                            currentUserId = currentUserId,
                            currentUserProfile = currentUserProfile,
                            peopleState = peopleState,
                            searchQuery = peopleSearchQuery,
                            onSearchQueryChange = mainViewModel::updatePeopleSearchQuery,
                            onMessagePerson = { person ->
                                mainViewModel.startDirectChat(person) { convId ->
                                    expandedSelectedChatId = convId
                                    activeTab = Routes.CHATS
                                }
                            },
                            onCallPerson = { person, isVideo ->
                                val pid = person.userId.orEmpty()
                                if (pid.isNotBlank()) {
                                    launchWithCallPermissions(
                                        PendingCallAction.Outgoing(
                                            target = CallTarget(
                                                userId = pid,
                                                displayName = person.displayName.orEmpty(),
                                                photoUrl = person.photoUrl.orEmpty(),
                                                conversationId = buildDirectConversationId(currentUserId, pid)
                                            ),
                                            isVideoCall = isVideo
                                        )
                                    )
                                }
                            },
                            onViewProfile = { person ->
                                person.userId?.takeIf(String::isNotBlank)?.let { expandedViewingUserId = it }
                            },
                            blockedUserIds = blockedUserIds,
                            connectedUserIds = connectedUserIds,
                            hasContactsPermission = hasContactsPermission,
                            isSyncingContacts = isSyncingContacts,
                            matchedContactUserIds = matchedContactUserIds,
                            localContactNamesByHash = localContactNamesByHash,
                            onRequestContactsSync = triggerContactsSyncFlow,
                            onLookupPhone = mainViewModel::lookupUserByPhone
                        )
                    } else if (activeTab == Routes.CALLS) {
                        CallsScreen(
                            calls = callHistory,
                            currentUserId = currentUserId,
                            blockedUserIds = blockedUserIds,
                            onCallBack = { target, isVideo ->
                                launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                            },
                            hasFloatingBottomBar = false
                        )
                    } else {
                        ProfileScreen(
                            userProfile = currentUserProfile,
                            privateUser = privateUser,
                            isBusy = isBusy,
                            onSaveProfile = mainViewModel::saveProfile,
                            onUpdatePrivacy = mainViewModel::updatePrivacyPreferences,
                            onSignOut = performSignOut,
                            isUploadingPhoto = isUploadingPhoto,
                            onUploadProfilePhoto = mainViewModel::uploadProfilePhoto,
                            onRemoveProfilePhoto = mainViewModel::removeProfilePhoto,
                            hasPhoneNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            blockedUserIds = blockedUserIds,
                            allPeople = allPeople,
                            onUnblockUser = { targetId -> mainViewModel.setUserBlocked(targetId, false) },
                            isNightMode = isDark,
                            onToggleNightMode = { themePrefs.toggleNightMode(isDark) },
                            themeMode = themePrefs.currentThemeMode(),
                            onSelectThemeMode = themePrefs::setThemeMode,
                            selectedAccentKey = themePrefs.accentThemeKey,
                            onSelectAccentTheme = themePrefs::updateAccentTheme,
                            fontSizeMode = themePrefs.fontSizeMode,
                            onSelectFontSizeMode = themePrefs::updateFontSizeMode,
                            hapticsEnabled = themePrefs.hapticsEnabled,
                            onToggleHaptics = themePrefs::updateHapticsEnabled,
                            reduceMotionEnabled = themePrefs.reduceMotionEnabled,
                            onToggleReduceMotion = themePrefs::updateReduceMotionEnabled,
                            reduceEffectsEnabled = themePrefs.reduceEffectsEnabled,
                            onToggleReduceEffects = themePrefs::updateReduceEffectsEnabled,
                            enterKeySends = themePrefs.enterKeySends,
                            onToggleEnterKeySends = themePrefs::updateEnterKeySends,
                            typingIndicatorEnabled = themePrefs.typingIndicatorEnabled,
                            onToggleTypingIndicator = themePrefs::updateTypingIndicatorEnabled,
                            onOpenNotifications = { expandedShowNotifications = true },
                            unreadNotificationsCount = totalUnread,
                            onOpenSavedMessages = currentUserProfile?.let { me ->
                                {
                                    mainViewModel.startDirectChat(me) { convId ->
                                        expandedSelectedChatId = convId
                                        activeTab = Routes.CHATS
                                    }
                                }
                            },
                            strictContactPrivacy = themePrefs.strictContactPrivacy,
                            onToggleStrictContactPrivacy = themePrefs::updateStrictContactPrivacy,
                            allowStrangerCalls = themePrefs.allowStrangerCalls,
                            onToggleAllowStrangerCalls = themePrefs::updateAllowStrangerCalls,
                            linkPreviewsEnabled = themePrefs.linkPreviewsEnabled,
                            onToggleLinkPreviews = themePrefs::updateLinkPreviewsEnabled,
                            tiltProtectionEnabled = themePrefs.tiltProtectionEnabled,
                            onToggleTiltProtection = themePrefs::updateTiltProtectionEnabled,
                            tiltProtectionSensitivity = themePrefs.tiltProtectionSensitivity,
                            onSelectTiltSensitivity = themePrefs::updateTiltProtectionSensitivity,
                            tiltProtectionApplyTo = themePrefs.tiltProtectionApplyTo,
                            onSelectTiltApplyTo = themePrefs::updateTiltProtectionApplyTo,
                            tiltBaselineVector = themePrefs.tiltBaselineVector,
                            onSaveTiltBaseline = themePrefs::saveTiltBaselineVector,
                            onTiltSettingsVisibilityChanged = { isTiltSettingsOpen = it },
                            usernameCheckState = usernameCheckState,
                            onUsernameChange = mainViewModel::onUsernameCheckChanged,
                            currentUserAvatars = currentUserAvatars,
                            usernameCooldownDays = usernameCooldownDays,
                            onRefreshUsernameCooldown = { mainViewModel.refreshUsernameCooldown() },
                            onSaveEditedProfile = mainViewModel::saveEditedProfile,
                            onFetchPublicSnapshot = mainViewModel::loadPublicUserSnapshot,
                            onResolveHandleToUid = mainViewModel::resolveHandleToUid,
                            onOpenUserProfileById = { targetUid ->
                                expandedViewingUserId = targetUid
                            },
                            onOpenConversationById = { convId ->
                                expandedSelectedChatId = convId
                                activeTab = Routes.CHATS
                            },
                            appLockEnabled = themePrefs.appLockEnabled,
                            onToggleAppLock = themePrefs::updateAppLockEnabled,
                            appLockTimeout = themePrefs.appLockTimeout,
                            onSelectAppLockTimeout = themePrefs::updateAppLockTimeout
                        )
                    }
                }
            }
        } else {
            LaunchedEffect(pendingDeepLinkId) {
                val targetId = pendingDeepLinkId
                if (!targetId.isNullOrBlank()) {
                    navController.navigate(Routes.chatRoom(targetId)) {
                        launchSingleTop = true
                    }
                    MessageNotificationCoordinator.consumeDeepLinkConversation()
                }
            }
            LaunchedEffect(pendingDeepLinkUserId) {
                val targetUserId = pendingDeepLinkUserId
                if (!targetUserId.isNullOrBlank()) {
                    navController.navigate(Routes.userProfile(targetUserId)) {
                        launchSingleTop = true
                    }
                    MessageNotificationCoordinator.consumeDeepLinkUser()
                }
            }
            LaunchedEffect(pendingDeepLinkHandle) {
                val targetHandle = pendingDeepLinkHandle
                if (!targetHandle.isNullOrBlank()) {
                    MessageNotificationCoordinator.consumeDeepLinkHandle()
                    mainViewModel.resolveHandleToUid(targetHandle) { uid, err ->
                        if (uid == currentUserId) {
                            navController.navigate(Routes.PROFILE) {
                                launchSingleTop = true
                            }
                        } else if (!uid.isNullOrBlank()) {
                            navController.navigate(Routes.userProfile(uid)) {
                                launchSingleTop = true
                            }
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(err ?: "User @$targetHandle not found")
                            }
                        }
                    }
                }
            }
            val showTopLevelNav = currentRoute in setOf(Routes.CHATS, Routes.PEOPLE, Routes.CALLS, Routes.PROFILE)
            val navigateTopLevel: (String) -> Unit = { route ->
                navController.navigate(route) {
                    popUpTo(Routes.CHATS) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
            val userEmailOrPhone = privateUser?.email?.takeIf { it.isNotBlank() }
                ?: Firebase.auth.currentUser?.phoneNumber

            val scaffoldContent: @Composable () -> Unit = {
                val showFloatingBottomBar = showTopLevelNav && !isMedium
                Scaffold(
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(bottom = if (showFloatingBottomBar) 88.dp else 12.dp)
                        )
                    },
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (showTopLevelNav && isMedium) {
                                PulseNavigationRail(
                                    selectedRoute = currentRoute,
                                    totalUnread = totalUnread,
                                    isDark = isDark,
                                    onToggleNightMode = { themePrefs.toggleNightMode(isDark) },
                                    onSelectRoute = navigateTopLevel
                                )
                                VerticalDivider(color = glassTokens.borderMid.copy(alpha = 0.35f))
                            }

                            val isReduceMotion = com.example.ui.components.useReduceMotion()
                        val pushingDetailRoutes = remember {
                            setOf(
                                Routes.CHAT_ROOM,
                                Routes.NOTIFICATIONS,
                                Routes.USER_PROFILE,
                                Routes.NOTIFICATION_HEALTH
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = Routes.CHATS,
                                    enterTransition = {
                                        val targetRoute = targetState.destination.route
                                        val pushingDetail = targetRoute in pushingDetailRoutes
                                        if (isReduceMotion || !pushingDetail) {
                                            fadeIn(tween(110, easing = UniversMotion.FluidOutEasing))
                                        } else {
                                            slideIntoContainer(
                                                AnimatedContentTransitionScope.SlideDirection.Start,
                                                animationSpec = tween(200, easing = UniversMotion.FluidOutEasing)
                                            ) + fadeIn(tween(140, easing = UniversMotion.FluidOutEasing))
                                        }
                                    },
                                    exitTransition = {
                                        val targetRoute = targetState.destination.route
                                        val pushingDetail = targetRoute in pushingDetailRoutes
                                        if (isReduceMotion || !pushingDetail) {
                                            fadeOut(tween(90, easing = UniversMotion.FluidOutEasing))
                                        } else {
                                            slideOutHorizontally(
                                                targetOffsetX = { -(it * 0.22f).toInt() },
                                                animationSpec = tween(200, easing = UniversMotion.FluidOutEasing)
                                            ) + fadeOut(tween(160, easing = UniversMotion.FluidOutEasing))
                                        }
                                    },
                                    popEnterTransition = {
                                        val poppingFromDetail = initialState.destination.route in pushingDetailRoutes
                                        if (isReduceMotion || !poppingFromDetail) {
                                            fadeIn(tween(110, easing = UniversMotion.FluidOutEasing))
                                        } else {
                                            slideInHorizontally(
                                                initialOffsetX = { -(it * 0.22f).toInt() },
                                                animationSpec = tween(190, easing = UniversMotion.FluidOutEasing)
                                            ) + fadeIn(tween(140, easing = UniversMotion.FluidOutEasing))
                                        }
                                    },
                                    popExitTransition = {
                                        val poppingFromDetail = initialState.destination.route in pushingDetailRoutes
                                        if (isReduceMotion || !poppingFromDetail) {
                                            fadeOut(tween(90, easing = UniversMotion.FluidOutEasing))
                                        } else {
                                            slideOutOfContainer(
                                                AnimatedContentTransitionScope.SlideDirection.End,
                                                animationSpec = tween(190, easing = UniversMotion.FluidOutEasing)
                                            ) + fadeOut(tween(150, easing = UniversMotion.FluidOutEasing))
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                            composable(Routes.CHATS) {
                                                CompositionLocalProvider(
                                                    com.example.ui.components.LocalNavAnimatedVisibilityScope provides this@composable
                                                ) {
                                                ChatsScreen(
                                                    currentUserId = currentUserId,
                                                    currentUserProfile = currentUserProfile,
                                                    conversationsState = conversationsState,
                                                    peopleState = peopleState,
                                                    searchQuery = searchQuery,
                                                    selectedFilter = chatFilter,
                                                    selectedConversationId = null,
                                                    onSearchQueryChange = mainViewModel::updateSearchQuery,
                                                    onSelectFilter = mainViewModel::selectChatFilter,
                                                    onOpenConversation = { convId ->
                                                        navController.navigate(Routes.chatRoom(convId))
                                                    },
                                                    onStartDirectChat = { person ->
                                                        mainViewModel.startDirectChat(person) { convId ->
                                                            navController.navigate(Routes.chatRoom(convId))
                                                        }
                                                    },
                                                    onCreateGroupChat = { title, topic, photoUrl, members ->
                                                        mainViewModel.createGroupChat(title, topic, members, photoUrl) { convId ->
                                                            navController.navigate(Routes.chatRoom(convId))
                                                        }
                                                    },
                                                    onDeleteConversation = { conversation, nextAdminUserId, onResult ->
                                                        mainViewModel.deleteOrLeaveConversation(conversation, nextAdminUserId, onResult)
                                                    },
                                                    onProfileClick = { navigateTopLevel(Routes.PROFILE) },
                                                    onOpenDrawer = if (!isMedium) {
                                                        { coroutineScope.launch { drawerState.open() } }
                                                    } else null,
                                                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                                    blockedUserIds = blockedUserIds,
                                                    matchedContactUserIds = matchedContactUserIds,
                                                    localContactNamesByHash = localContactNamesByHash,
                                                    strictContactPrivacy = themePrefs.strictContactPrivacy,
                                                    callHistory = callHistory,
                                                    onTogglePinConversation = mainViewModel::togglePinConversation,
                                                    onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                                                    onToggleMarkUnread = mainViewModel::toggleMarkUnread,
                                                    onStartCall = { target, isVideo ->
                                                        launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                                    },
                                                    externalNewChatTrigger = newChatTrigger,
                                                    externalNewGroupTrigger = newGroupTrigger,
                                                    externalCallHistoryTrigger = callHistoryTrigger,
                                                    chatDrafts = themePrefs.chatDrafts,
                                                    onLookupPhone = mainViewModel::lookupUserByPhone,
                                                    onLookupUsername = mainViewModel::lookupUserByUsername,
                                                    onRetry = mainViewModel::retryConversations,
                                                    hasFloatingBottomBar = showFloatingBottomBar,
                                                    hiddenConversationIds = themePrefs.hiddenConversationIds,
                                                    chatPreviewHiddenIds = themePrefs.chatPreviewHiddenIds,
                                                    globalShowMessagePreviews = themePrefs.showMessagePreviews,
                                                    onToggleHideConversation = { conv, hide ->
                                                        val cid = conv.id.orEmpty()
                                                        if (cid.isNotBlank()) {
                                                            themePrefs.setConversationHidden(cid, hide)
                                                        }
                                                    },
                                                    onLockedFolderOpenChanged = { isLockedChatsFolderOpen = it },
                                                    pendingOutboxCount = outboxStatus.pendingCount,
                                                    isFlushingOutbox = outboxStatus.isFlushing,
                                                    isOutboxOnline = outboxStatus.isOnline,
                                                    onFlushOutbox = appOutboxDispatcher::refreshAndFlush
                                                )
                                                }
                                        }

                                        composable(Routes.CALLS) {
                                                CallsScreen(
                                                    calls = callHistory,
                                                    currentUserId = currentUserId,
                                                    blockedUserIds = blockedUserIds,
                                                    onCallBack = { target, isVideo ->
                                                        launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                                    },
                                                    hasFloatingBottomBar = showFloatingBottomBar
                                                )
                                        }

                                        composable(Routes.PEOPLE) {
                                                PeopleScreen(
                                                    currentUserId = currentUserId,
                                                    currentUserProfile = currentUserProfile,
                                                    peopleState = peopleState,
                                                    searchQuery = peopleSearchQuery,
                                                    onSearchQueryChange = mainViewModel::updatePeopleSearchQuery,
                                                    onMessagePerson = { person ->
                                                        mainViewModel.startDirectChat(person) { convId ->
                                                            navController.navigate(Routes.chatRoom(convId))
                                                        }
                                                    },
                                                    onCallPerson = { person, isVideo ->
                                                        val pid = person.userId.orEmpty()
                                                        if (pid.isNotBlank()) {
                                                            launchWithCallPermissions(
                                                                PendingCallAction.Outgoing(
                                                                    target = CallTarget(
                                                                        userId = pid,
                                                                        displayName = person.displayName.orEmpty(),
                                                                        photoUrl = person.photoUrl.orEmpty(),
                                                                        conversationId = buildDirectConversationId(currentUserId, pid)
                                                                    ),
                                                                    isVideoCall = isVideo
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onViewProfile = { person ->
                                                        person.userId?.takeIf(String::isNotBlank)?.let { pid ->
                                                            navController.navigate(Routes.userProfile(pid))
                                                        }
                                                    },
                                                    blockedUserIds = blockedUserIds,
                                                    connectedUserIds = connectedUserIds,
                                                    hasContactsPermission = hasContactsPermission,
                                                    isSyncingContacts = isSyncingContacts,
                                                    matchedContactUserIds = matchedContactUserIds,
                                                    localContactNamesByHash = localContactNamesByHash,
                                                    onRequestContactsSync = triggerContactsSyncFlow,
                                                    onLookupPhone = mainViewModel::lookupUserByPhone,
                                                    showBackButton = false,
                                                    onBack = { navController.popBackStack() }
                                                )
                                        }

                                        composable(Routes.PROFILE) {
                                                ProfileScreen(
                                                    userProfile = currentUserProfile,
                                                    privateUser = privateUser,
                                                    isBusy = isBusy,
                                                    onSaveProfile = mainViewModel::saveProfile,
                                                    onUpdatePrivacy = mainViewModel::updatePrivacyPreferences,
                                                    onSignOut = performSignOut,
                                                    isUploadingPhoto = isUploadingPhoto,
                                                    onUploadProfilePhoto = mainViewModel::uploadProfilePhoto,
                                                    onRemoveProfilePhoto = mainViewModel::removeProfilePhoto,
                                                    hasPhoneNotificationPermission = hasNotificationPermission,
                                                    onRequestNotificationPermission = {
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                        }
                                                    },
                                                    blockedUserIds = blockedUserIds,
                                                    allPeople = allPeople,
                                                    onUnblockUser = { targetId -> mainViewModel.setUserBlocked(targetId, false) },
                                                    showBackButton = false,
                                                    onBack = { navController.popBackStack() },
                                                    isNightMode = isDark,
                                                    onToggleNightMode = { themePrefs.toggleNightMode(isDark) },
                                                    themeMode = themePrefs.currentThemeMode(),
                                                    onSelectThemeMode = themePrefs::setThemeMode,
                                                    selectedAccentKey = themePrefs.accentThemeKey,
                                                    onSelectAccentTheme = themePrefs::updateAccentTheme,
                                                    fontSizeMode = themePrefs.fontSizeMode,
                                                    onSelectFontSizeMode = themePrefs::updateFontSizeMode,
                                                    hapticsEnabled = themePrefs.hapticsEnabled,
                                                    onToggleHaptics = themePrefs::updateHapticsEnabled,
                                                    reduceMotionEnabled = themePrefs.reduceMotionEnabled,
                                                    onToggleReduceMotion = themePrefs::updateReduceMotionEnabled,
                                                    reduceEffectsEnabled = themePrefs.reduceEffectsEnabled,
                                                    onToggleReduceEffects = themePrefs::updateReduceEffectsEnabled,
                                                    enterKeySends = themePrefs.enterKeySends,
                                                    onToggleEnterKeySends = themePrefs::updateEnterKeySends,
                                                    typingIndicatorEnabled = themePrefs.typingIndicatorEnabled,
                                                    onToggleTypingIndicator = themePrefs::updateTypingIndicatorEnabled,
                                                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                                    unreadNotificationsCount = totalUnread,
                                                    onOpenSavedMessages = currentUserProfile?.let { me ->
                                                        {
                                                            mainViewModel.startDirectChat(me) { convId ->
                                                                navController.navigate(Routes.chatRoom(convId))
                                                            }
                                                        }
                                                    },
                                                    strictContactPrivacy = themePrefs.strictContactPrivacy,
                                                    onToggleStrictContactPrivacy = themePrefs::updateStrictContactPrivacy,
                                                    allowStrangerCalls = themePrefs.allowStrangerCalls,
                                                    onToggleAllowStrangerCalls = themePrefs::updateAllowStrangerCalls,
                                                    linkPreviewsEnabled = themePrefs.linkPreviewsEnabled,
                                                    onToggleLinkPreviews = themePrefs::updateLinkPreviewsEnabled,
                                                    tiltProtectionEnabled = themePrefs.tiltProtectionEnabled,
                                                    onToggleTiltProtection = themePrefs::updateTiltProtectionEnabled,
                                                    tiltProtectionSensitivity = themePrefs.tiltProtectionSensitivity,
                                                    onSelectTiltSensitivity = themePrefs::updateTiltProtectionSensitivity,
                                                    tiltProtectionApplyTo = themePrefs.tiltProtectionApplyTo,
                                                    onSelectTiltApplyTo = themePrefs::updateTiltProtectionApplyTo,
                                                    tiltBaselineVector = themePrefs.tiltBaselineVector,
                                                    onSaveTiltBaseline = themePrefs::saveTiltBaselineVector,
                                                    onTiltSettingsVisibilityChanged = { isTiltSettingsOpen = it },
                                                    usernameCheckState = usernameCheckState,
                                                    onUsernameChange = mainViewModel::onUsernameCheckChanged,
                                                    currentUserAvatars = currentUserAvatars,
                                                    usernameCooldownDays = usernameCooldownDays,
                                                    onRefreshUsernameCooldown = { mainViewModel.refreshUsernameCooldown() },
                                                    onSaveEditedProfile = mainViewModel::saveEditedProfile,
                                                    onFetchPublicSnapshot = mainViewModel::loadPublicUserSnapshot,
                                                    onResolveHandleToUid = mainViewModel::resolveHandleToUid,
                                                    onOpenUserProfileById = { targetUid ->
                                                        navController.navigate(Routes.userProfile(targetUid)) {
                                                            launchSingleTop = true
                                                        }
                                                    },
                                                    onOpenConversationById = { convId ->
                                                        navController.navigate(Routes.chatRoom(convId)) {
                                                            launchSingleTop = true
                                                        }
                                                    },
                                                    appLockEnabled = themePrefs.appLockEnabled,
                                                    onToggleAppLock = themePrefs::updateAppLockEnabled,
                                                    appLockTimeout = themePrefs.appLockTimeout,
                                                    onSelectAppLockTimeout = themePrefs::updateAppLockTimeout
                                                )
                                        }

                                        composable(route = Routes.NOTIFICATIONS) {
                                                NotificationsScreen(
                                                    currentUserId = currentUserId,
                                                    conversations = allConversations,
                                                    people = allPeople,
                                                    callHistory = callHistory,
                                                    blockedUserIds = blockedUserIds,
                                                    notificationsEnabled = notificationsEnabled,
                                                    hasPhoneNotificationPermission = hasNotificationPermission,
                                                    inAppBannersEnabled = themePrefs.inAppBannersEnabled,
                                                    showMessagePreviews = themePrefs.showMessagePreviews,
                                                    vibrateEnabled = themePrefs.vibrateEnabled,
                                                    onBack = { navController.popBackStack() },
                                                    onOpenConversation = { convId ->
                                                        navController.navigate(Routes.chatRoom(convId)) {
                                                            launchSingleTop = true
                                                        }
                                                    },
                                                    onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                                                    onMarkAllRead = mainViewModel::markAllConversationsRead,
                                                    onCallBack = { target, isVideo ->
                                                        launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                                    },
                                                    onToggleNotificationsEnabled = { enabled ->
                                                        if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                        }
                                                        mainViewModel.updatePrivacyPreferences(readReceiptsEnabled, enabled)
                                                    },
                                                    onRequestNotificationPermission = {
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                        }
                                                    },
                                                    onToggleInAppBanners = themePrefs::updateInAppBanners,
                                                    onToggleShowMessagePreviews = themePrefs::updateShowMessagePreviews,
                                                    onToggleVibrate = themePrefs::updateVibrate,
                                                    onOpenHealthCheck = { navController.navigate(Routes.NOTIFICATION_HEALTH) }
                                                )
                                        }

                                        composable(route = Routes.NOTIFICATION_HEALTH) {
                                                NotificationHealthCheckScreen(
                                                    currentUserId = currentUserId,
                                                    onBack = { navController.popBackStack() }
                                                )
                                        }

                                        composable(
                                            route = Routes.USER_PROFILE,
                                            arguments = listOf(navArgument("userId") { type = NavType.StringType })
                                        ) { entry ->
                                            val targetUserId = entry.arguments?.getString("userId")?.trim().orEmpty()
                                            if (targetUserId.isBlank()) {
                                                LaunchedEffect(Unit) { navController.popBackStack() }
                                                return@composable
                                            }
                                                val targetProfile = remember(targetUserId, allPeople, allConversations, currentUserProfile) {
                                                    resolveTargetUserProfile(targetUserId, allPeople, allConversations, currentUserProfile)
                                                }
                                                UserProfileDetailScreen(
                                                    profile = targetProfile,
                                                    targetUserId = targetUserId,
                                                    isBlocked = targetUserId in blockedUserIds,
                                                    onBack = { navController.popBackStack() },
                                                    onStartChat = { person ->
                                                        mainViewModel.startDirectChat(person) { convId ->
                                                            navController.navigate(Routes.chatRoom(convId)) {
                                                                launchSingleTop = true
                                                            }
                                                        }
                                                    },
                                                    onVoiceCall = { person ->
                                                        val pid = person.userId.orEmpty()
                                                        if (pid.isNotBlank()) {
                                                            launchWithCallPermissions(
                                                                PendingCallAction.Outgoing(
                                                                    target = CallTarget(
                                                                        userId = pid,
                                                                        displayName = person.displayName.orEmpty(),
                                                                        photoUrl = person.photoUrl.orEmpty(),
                                                                        conversationId = buildDirectConversationId(currentUserId, pid)
                                                                    ),
                                                                    isVideoCall = false
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onVideoCall = { person ->
                                                        val pid = person.userId.orEmpty()
                                                        if (pid.isNotBlank()) {
                                                            launchWithCallPermissions(
                                                                PendingCallAction.Outgoing(
                                                                    target = CallTarget(
                                                                        userId = pid,
                                                                        displayName = person.displayName.orEmpty(),
                                                                        photoUrl = person.photoUrl.orEmpty(),
                                                                        conversationId = buildDirectConversationId(currentUserId, pid)
                                                                    ),
                                                                    isVideoCall = true
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onToggleBlock = { person ->
                                                        val pid = person.userId.orEmpty()
                                                        if (pid.isNotBlank()) {
                                                            mainViewModel.setUserBlocked(pid, pid !in blockedUserIds)
                                                        }
                                                    },
                                                    onFetchFreshSnapshot = mainViewModel::loadPublicUserSnapshot
                                                )
                                        }

                                        composable(
                                            route = Routes.CHAT_ROOM,
                                            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                                        ) { entry ->
                                            val conversationId = entry.arguments?.getString("conversationId")?.trim().orEmpty()
                                            if (conversationId.isBlank()) {
                                                LaunchedEffect(Unit) { navController.popBackStack() }
                                                return@composable
                                            }
                                                val chatRoomVm: ChatRoomViewModel = viewModel(
                                                    key = "${currentUserId}_$conversationId",
                                                    factory = viewModelFactory {
                                                        initializer {
                                                            val app = checkNotNull(this[APPLICATION_KEY])
                                                            val db = FirebaseBootstrap.firestore(app)
                                                            val localDb = UniversDatabase.getInstance(app)
                                                            val initialConv = allConversations.firstOrNull { it.id == conversationId }
                                                            ChatRoomViewModel(
                                                                repository = MessagingRepository(
                                                                    db = db,
                                                                    auth = FirebaseBootstrap.auth(app),
                                                                    localDb = localDb
                                                                ),
                                                                conversationId = conversationId,
                                                                currentUserId = currentUserId,
                                                                applicationContext = app.applicationContext,
                                                                initialConversation = initialConv
                                                            )
                                                        }
                                                    }
                                                )
                                                CompositionLocalProvider(
                                                    com.example.ui.components.LocalNavAnimatedVisibilityScope provides this@composable
                                                ) {
                                                ChatRoomScreen(
                                                    viewModel = chatRoomVm,
                                                    currentUserProfile = currentUserProfile,
                                                    allPeople = allPeople,
                                                    readReceiptsEnabled = readReceiptsEnabled,
                                                    showBackButton = true,
                                                    onBack = { navController.popBackStack() },
                                                    onStartCall = { target, isVideo ->
                                                        launchWithCallPermissions(PendingCallAction.Outgoing(target, isVideo))
                                                    },
                                                    allConversations = allConversations,
                                                    blockedUserIds = blockedUserIds,
                                                    onTogglePinConversation = mainViewModel::togglePinConversation,
                                                    onToggleMuteConversation = mainViewModel::toggleMuteConversation,
                                                    showNotificationPreview = themePrefs.isChatNotificationPreviewEnabled(conversationId),
                                                    onToggleNotificationPreview = { show ->
                                                        themePrefs.setChatNotificationPreviewEnabled(conversationId, show)
                                                    },
                                                    isConversationHidden = themePrefs.isConversationHidden(conversationId),
                                                    onToggleHideConversation = { hidden ->
                                                        themePrefs.setConversationHidden(conversationId, hidden)
                                                    },
                                                    voicePlaybackSpeed = themePrefs.voicePlaybackSpeed,
                                                    onVoicePlaybackSpeedChanged = themePrefs::updateVoicePlaybackSpeed,
                                                    onToggleBlockUser = mainViewModel::setUserBlocked,
                                                    onOpenUserProfile = { targetUid ->
                                                        navController.navigate(Routes.userProfile(targetUid))
                                                    },
                                                    linkPreviewsEnabled = themePrefs.linkPreviewsEnabled,
                                                    enterKeySends = themePrefs.enterKeySends,
                                                    typingIndicatorEnabled = themePrefs.typingIndicatorEnabled,
                                                    initialDraftText = themePrefs.draftFor(conversationId),
                                                    onDraftTextChanged = { themePrefs.updateDraft(conversationId, it) },
                                                    chatWallpaper = themePrefs.wallpaperFor(conversationId),
                                                    onChatWallpaperChanged = { wp -> themePrefs.setChatWallpaper(conversationId, wp) }
                                                )
                                                }
                                        }
                                    }
                                }
                        }

                        // Floating translucent capsule bottom tab bar
                        AnimatedVisibility(
                            visible = showFloatingBottomBar,
                            enter = fadeIn(Motion.fadeTween()),
                            exit = fadeOut(Motion.fadeTween()),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            val tabItems = remember(totalUnread) {
                                listOf(
                                    FloatingTabItem(
                                        route = Routes.CHATS,
                                        label = "Chats",
                                        selectedIcon = Icons.AutoMirrored.Rounded.Chat,
                                        unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
                                        badgeCount = totalUnread,
                                        testTag = "bottom_nav_chats"
                                    ),
                                    FloatingTabItem(
                                        route = Routes.PEOPLE,
                                        label = "Contacts",
                                        selectedIcon = Icons.Rounded.Groups,
                                        unselectedIcon = Icons.Outlined.Groups,
                                        testTag = "bottom_nav_people"
                                    ),
                                    FloatingTabItem(
                                        route = Routes.CALLS,
                                        label = "Calls",
                                        selectedIcon = Icons.Rounded.Call,
                                        unselectedIcon = Icons.Outlined.Call,
                                        testTag = "bottom_nav_calls"
                                    ),
                                    FloatingTabItem(
                                        route = Routes.PROFILE,
                                        label = "Settings",
                                        selectedIcon = Icons.Rounded.Settings,
                                        unselectedIcon = Icons.Outlined.Settings,
                                        testTag = "bottom_nav_profile"
                                    )
                                )
                            }
                            FloatingTabBar(
                                items = tabItems,
                                selectedRoute = currentRoute,
                                onSelectRoute = navigateTopLevel,
                                onNewMessageClick = {
                                    if (currentRoute != Routes.CHATS) {
                                        navigateTopLevel(Routes.CHATS)
                                    }
                                    newChatTrigger += 1
                                },
                                reduceEffectsEnabled = themePrefs.reduceEffectsEnabled
                            )
                        }
                    }
                }
            }

            if (!isMedium) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = currentRoute == Routes.CHATS,
                    drawerContent = {
                        TelegramDrawerContent(
                            currentUserProfile = currentUserProfile,
                            userEmailOrPhone = userEmailOrPhone,
                            onToggleNightMode = { themePrefs.toggleNightMode(isDark) },
                            onNewGroupClick = {
                                coroutineScope.launch { drawerState.close() }
                                newGroupTrigger += 1
                            },
                            onContactsClick = {
                                coroutineScope.launch { drawerState.close() }
                                navigateTopLevel(Routes.PEOPLE)
                            },
                            onCallsClick = {
                                coroutineScope.launch { drawerState.close() }
                                navigateTopLevel(Routes.CALLS)
                            },
                            onSavedMessagesClick = {
                                coroutineScope.launch { drawerState.close() }
                                currentUserProfile?.let { me ->
                                    mainViewModel.startDirectChat(me) { convId ->
                                        navController.navigate(Routes.chatRoom(convId))
                                    }
                                }
                            },
                            onSettingsClick = {
                                coroutineScope.launch { drawerState.close() }
                                navigateTopLevel(Routes.PROFILE)
                            },
                            onSignOutClick = {
                                coroutineScope.launch { drawerState.close() }
                                performSignOut()
                            },
                            onNotificationsClick = {
                                coroutineScope.launch { drawerState.close() }
                                navController.navigate(Routes.NOTIFICATIONS)
                            },
                            unreadNotificationsCount = totalUnread
                        )
                    }
                ) {
                    scaffoldContent()
                }
            } else {
                scaffoldContent()
            }
        }

        val isPipEligibleForVideoCall = callState.session?.isVideoCall == true &&
            !callState.isMinimized &&
            callState.phase != CallConnectionPhase.IDLE &&
            callState.phase != CallConnectionPhase.ENDED
        val hostActivity = context as? MainActivity
        LaunchedEffect(isPipEligibleForVideoCall, hostActivity) {
            hostActivity?.updateVideoCallPipEligibility(isPipEligibleForVideoCall)
        }
        DisposableEffect(hostActivity) {
            onDispose {
                hostActivity?.updateVideoCallPipEligibility(false)
            }
        }

        TiltProtectionOverlay(
            visible = isTiltOverlayVisible && isTiltProtectedScreenVisible && !isAppLocked
        )

        val shouldShowAppLockOverlay =
            (isAppLocked && themePrefs.appLockEnabled && !isCallActiveOrIncoming) ||
                appLockPhase.isOverlayBlocking
        LaunchedEffect(isAppLocked, themePrefs.appLockEnabled, isCallActiveOrIncoming, isAppResumed) {
            if (isAppLocked && themePrefs.appLockEnabled && !isCallActiveOrIncoming && isAppResumed &&
                appLockPhase == com.example.ui.components.BubbleUnlockPhase.IDLE
            ) {
                triggerAppUnlock()
            }
        }
        if (shouldShowAppLockOverlay) {
            com.example.privacy.AppLockOverlay(
                onUnlockClick = triggerAppUnlock,
                unlockPhase = appLockPhase,
                onCancelUnlock = cancelAppUnlock,
                onWaveMidpoint = {
                    isAppLocked = false
                    appLockError = null
                },
                onWaveFinished = {
                    isAppLocked = false
                    appLockError = null
                    appLockPhase = com.example.ui.components.BubbleUnlockPhase.IDLE
                },
                errorMessage = appLockError
            )
        }

        CallHostOverlay(
            currentUserId = currentUserId,
            incomingCall = incomingCall,
            callState = callState,
            durationSecondsFlow = callViewModel.callDurationSeconds,
            audioLevelFlow = callViewModel.audioLevel,
            currentUserName = currentUserProfile?.displayName?.takeIf { it.isNotBlank() } ?: "You",
            currentUserPhotoUrl = currentUserProfile?.photoUrl,
            isInPipMode = isInPipMode,
            onAcceptIncoming = { session ->
                launchWithCallPermissions(PendingCallAction.Accept(session))
            },
            onDeclineIncoming = callViewModel::declineIncomingCall,
            onHangUp = callViewModel::hangUp,
            onToggleMute = callViewModel::toggleMute,
            onToggleSpeaker = callViewModel::toggleSpeaker,
            onToggleCamera = callViewModel::toggleCamera,
            onSwitchCamera = callViewModel::switchCamera,
            onCycleQuality = callViewModel::cycleVideoQualityPreset,
            onSetMinimized = callViewModel::setMinimized,
            onAttachLocalRenderer = callViewModel::attachLocalRenderer,
            onDetachLocalRenderer = callViewModel::detachLocalRenderer,
            onAttachRemoteRenderer = callViewModel::attachRemoteRenderer,
            onDetachRemoteRenderer = callViewModel::detachRemoteRenderer
        )

        IosInAppNotificationBanner(
            banner = if (!isInPipMode && themePrefs.inAppBannersEnabled) activeBanner else null,
            showMessagePreview = themePrefs.showMessagePreviews,
            onOpenConversation = { convId ->
                activeBanner = null
                MessageNotificationCoordinator.emitDeepLinkConversation(convId)
            },
            onDismiss = { activeBanner = null },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        callPermissionMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { callPermissionMessage = null },
                title = { Text("Permission needed for calls") },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = { callPermissionMessage = null }) {
                        Text("OK")
                    }
                }
            )
        }

        if (showContactsPromptDialog && !needsProfileSetup) {
            ContactsPermissionPromptDialog(
                onAllowContacts = {
                    showContactsPromptDialog = false
                    coroutineScope.launch(Dispatchers.IO) {
                        DeviceContactsManager.markContactsPromptSeen(context, currentUserId)
                    }
                    requestContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onDismiss = {
                    showContactsPromptDialog = false
                    coroutineScope.launch(Dispatchers.IO) {
                        DeviceContactsManager.markContactsPromptSeen(context, currentUserId)
                    }
                }
            )
        }
        }
        }
    }
}

private sealed interface PendingCallAction {
    val needsCamera: Boolean

    data class Outgoing(val target: CallTarget, val isVideoCall: Boolean) : PendingCallAction {
        override val needsCamera: Boolean get() = isVideoCall
    }

    data class Accept(val session: CallSession) : PendingCallAction {
        override val needsCamera: Boolean get() = session.isVideoCall
    }
}

@Composable
private fun EmptyExpandedChatPane() {
    val tokens = LocalGlassTokens.current
    Box(modifier = Modifier.fillMaxSize()) {
        TelegramChatWallpaper()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            val pillBg = when {
                tokens.isOled -> Color(0xFF0A0A0A)
                tokens.isDark -> tokens.surfaceElevated
                else -> Color.White
            }
            androidx.compose.material3.Surface(
                shape = CircleShape,
                color = pillBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, tokens.borderArchitectural),
                shadowElevation = if (tokens.isOled) 0.dp else 4.dp
            ) {
                Text(
                    text = "Select a chat to start messaging",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            }
        }
    }
}

/**
 * Floating Liquid Glass bottom navigation bar with a translucent droplet selection blob
 * that stretches horizontally and slides smoothly between tabs.
 */
@Composable
private fun UniversBottomNavigationBar(
    selectedRoute: String?,
    totalUnread: Long,
    onSelectRoute: (String) -> Unit
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

    val selectedIndex = when (selectedRoute) {
        Routes.PEOPLE -> 1
        Routes.PROFILE -> 2
        else -> 0
    }

    val barBg = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF0A0A0A)
        else -> Color(0xFFFFFFFF)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = tokens.borderArchitectural
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidBottomTabItem(
                selected = selectedIndex == 0,
                label = "Chats",
                icon = if (selectedIndex == 0) Icons.AutoMirrored.Rounded.Chat else Icons.AutoMirrored.Outlined.Chat,
                badgeCount = totalUnread,
                testTag = "bottom_nav_chats",
                onClick = {
                    if (selectedIndex != 0) haptics.selectionTick()
                    onSelectRoute(Routes.CHATS)
                },
                modifier = Modifier.weight(1f)
            )
            LiquidBottomTabItem(
                selected = selectedIndex == 1,
                label = "Contacts",
                icon = if (selectedIndex == 1) Icons.Rounded.Groups else Icons.Outlined.Groups,
                badgeCount = 0L,
                testTag = "bottom_nav_people",
                onClick = {
                    if (selectedIndex != 1) haptics.selectionTick()
                    onSelectRoute(Routes.PEOPLE)
                },
                modifier = Modifier.weight(1f)
            )
            LiquidBottomTabItem(
                selected = selectedIndex == 2,
                label = "Settings",
                icon = if (selectedIndex == 2) Icons.Rounded.Settings else Icons.Outlined.Settings,
                badgeCount = 0L,
                testTag = "bottom_nav_profile",
                onClick = {
                    if (selectedIndex != 2) haptics.selectionTick()
                    onSelectRoute(Routes.PROFILE)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LiquidBottomTabItem(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeCount: Long,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val iconColor by animateColorAsState(
        targetValue = if (selected) tokens.onAccent else tokens.textSecondary,
        animationSpec = Motion.fastTween(),
        label = "bottom_tab_icon_color"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) tokens.textPrimary else tokens.textSecondary,
        animationSpec = Motion.fastTween(),
        label = "bottom_tab_label_color"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) tokens.accentBlue else Color.Transparent,
        animationSpec = Motion.fastTween(),
        label = "bottom_tab_pill_bg"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(56.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(pillBg)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
            if (badgeCount > 0L) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-4).dp, y = 1.dp)
                        .defaultMinSize(minWidth = 17.dp, minHeight = 16.dp)
                        .clip(CircleShape)
                        .background(tokens.accentBlue)
                        .border(1.5.dp, tokens.canvasBase, CircleShape)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = if (badgeCount > 99L) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = tokens.onAccent
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun PulseNavigationRail(
    selectedRoute: String?,
    totalUnread: Long,
    isDark: Boolean,
    onToggleNightMode: () -> Unit,
    onSelectRoute: (String) -> Unit
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val railItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = tokens.onAccent,
        selectedTextColor = tokens.textPrimary,
        indicatorColor = tokens.accentBlue,
        unselectedIconColor = tokens.textSecondary,
        unselectedTextColor = tokens.textSecondary
    )
    val railBg = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF0A0A0A)
        else -> Color(0xFFFFFFFF)
    }

    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(20.dp),
        color = railBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, tokens.borderArchitectural),
        shadowElevation = if (tokens.isOled) 0.dp else 2.dp,
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            header = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TelegramLogoMark(size = 40.dp)
                }
            }
        ) {
            NavigationRailItem(
                selected = selectedRoute == Routes.CHATS,
                onClick = {
                    if (selectedRoute != Routes.CHATS) haptics.selectionTick()
                    onSelectRoute(Routes.CHATS)
                },
                colors = railItemColors,
                icon = {
                    BadgedBox(
                        badge = {
                            if (totalUnread > 0L) {
                                Badge(
                                    containerColor = tokens.accentBlue,
                                    contentColor = tokens.onAccent
                                ) {
                                    Text(if (totalUnread > 99L) "99+" else totalUnread.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (selectedRoute == Routes.CHATS) Icons.AutoMirrored.Rounded.Chat else Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Chats"
                        )
                    }
                },
                label = { Text("Chats", fontWeight = FontWeight.Medium) },
                modifier = Modifier.testTag("nav_chats")
            )
            NavigationRailItem(
                selected = selectedRoute == Routes.PEOPLE,
                onClick = {
                    if (selectedRoute != Routes.PEOPLE) haptics.selectionTick()
                    onSelectRoute(Routes.PEOPLE)
                },
                colors = railItemColors,
                icon = {
                    Icon(
                        imageVector = if (selectedRoute == Routes.PEOPLE) Icons.Rounded.Groups else Icons.Outlined.Groups,
                        contentDescription = "Contacts"
                    )
                },
                label = { Text("Contacts", fontWeight = FontWeight.Medium) },
                modifier = Modifier.testTag("nav_people")
            )
            NavigationRailItem(
                selected = selectedRoute == Routes.CALLS,
                onClick = {
                    if (selectedRoute != Routes.CALLS) haptics.selectionTick()
                    onSelectRoute(Routes.CALLS)
                },
                colors = railItemColors,
                icon = {
                    Icon(
                        imageVector = if (selectedRoute == Routes.CALLS) Icons.Rounded.Call else Icons.Outlined.Call,
                        contentDescription = "Calls"
                    )
                },
                label = { Text("Calls", fontWeight = FontWeight.Medium) },
                modifier = Modifier.testTag("nav_calls")
            )
            NavigationRailItem(
                selected = selectedRoute == Routes.PROFILE,
                onClick = {
                    if (selectedRoute != Routes.PROFILE) haptics.selectionTick()
                    onSelectRoute(Routes.PROFILE)
                },
                colors = railItemColors,
                icon = {
                    Icon(
                        imageVector = if (selectedRoute == Routes.PROFILE) Icons.Rounded.Settings else Icons.Outlined.Settings,
                        contentDescription = "Settings"
                    )
                },
                label = { Text("Settings", fontWeight = FontWeight.Medium) },
                modifier = Modifier.testTag("nav_profile")
            )

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = {
                    haptics.selectionTick()
                    onToggleNightMode()
                },
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .size(48.dp)
                    .testTag("rail_night_mode_toggle")
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                    tint = tokens.textSecondary
                )
            }
        }
    }
}

private fun resolveTargetUserProfile(
    targetUserId: String,
    allPeople: List<UserProfile>,
    allConversations: List<Conversation>,
    currentUserProfile: UserProfile?
): UserProfile? {
    if (targetUserId.isBlank()) return null
    allPeople.firstOrNull { it.userId == targetUserId }?.let { return it }
    if (currentUserProfile?.userId == targetUserId) return currentUserProfile
    val fallbackConv = allConversations.firstOrNull { targetUserId in it.members.orEmpty() } ?: return null
    val name = fallbackConv.participantNames?.get(targetUserId)?.takeIf { it.isNotBlank() } ?: "Member"
    val photo = fallbackConv.participantPhotos?.get(targetUserId).orEmpty()
    return UserProfile(
        id = targetUserId,
        userId = targetUserId,
        displayName = name,
        handle = "",
        bio = "",
        photoUrl = photo,
        isOnline = false,
        isDiscoverable = false
    )
}

