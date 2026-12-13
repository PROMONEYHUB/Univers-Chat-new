package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Conversation
import com.example.data.model.PrivateUser
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.auth.CountryDialCode
import com.example.ui.auth.ModernCountryPickerDialog
import com.example.ui.auth.ModernSignInScreen
import com.example.ui.auth.ModernSignUpScreen
import com.example.ui.auth.ModernVerifyOtpScreen
import com.example.ui.auth.rememberTossOtpAnimationController
import com.example.ui.components.LocalReduceMotion
import com.example.ui.screens.CallHostOverlay
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.NotificationHealthCheckScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.PhotoLightboxDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.UniversDrawerContent
import com.example.ui.screens.UserProfileDetailScreen
import com.example.ui.theme.AppTheme
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.ChatFilter
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxxhdpi")
class MainActivityStartupTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun ensureFirebase(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:344762714546:android:e9eb3c36ffdaa886d3fcab")
                    .setProjectId("gen-lang-client-0069436027")
                    .setApiKey("AIzaSyFakeKey")
                    .build()
            )
        }
    }

    @Test
    fun coldStart_decodesBoundedLogoAndStartsMainActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ensureFirebase(context)

        val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_universchat_logo)
        assertNotNull(bmp)
        assertTrue(
            "Expected bounded xxxhdpi logo (<=384x384), got ${bmp.width}x${bmp.height}",
            bmp.width <= 384 && bmp.height <= 384
        )
        assertTrue(
            "Expected bounded bitmap memory (<1MB), got ${bmp.allocationByteCount}",
            bmp.allocationByteCount < 1_000_000
        )

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNotNull(controller.get())
    }

    @Test
    fun authScreens_renderCleanlyAtXxxhdpi() {
        composeRule.setContent {
            AppTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReduceMotion provides false) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ModernSignInScreen(
                            phoneInput = "9876543210",
                            onPhoneInputChange = {},
                            selectedCountry = CountryDialCode("IN", "India", "+91"),
                            onCountryClick = {},
                            isPhoneValid = true,
                            isPhoneLoading = false,
                            isServerWakingUp = false,
                            errorMessage = null,
                            onContinue = {},
                            onNavigateSignUp = {}
                        )
                        ModernSignUpScreen(
                            nameInput = "Alice",
                            onNameInputChange = {},
                            phoneInput = "9876543210",
                            onPhoneInputChange = {},
                            selectedCountry = CountryDialCode("IN", "India", "+91"),
                            onCountryClick = {},
                            isSignUpValid = true,
                            isPhoneLoading = false,
                            isServerWakingUp = false,
                            errorMessage = null,
                            onContinue = {},
                            onNavigateSignIn = {}
                        )
                        val ctrl = rememberTossOtpAnimationController()
                        ModernVerifyOtpScreen(
                            submittedPhoneE164 = "+919876543210",
                            otpCode = "123456",
                            onOtpCodeChange = {},
                            otpAnimationController = ctrl,
                            resendSecondsRemaining = 45,
                            isPhoneLoading = false,
                            isServerWakingUp = false,
                            errorMessage = null,
                            onChangeNumber = {},
                            onResend = {},
                            onDemoLogin = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun signedInScreens_renderCleanlyAtXxxhdpi() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ensureFirebase(context)

        val me = UserProfile(userId = "u1", displayName = "Alice", handle = "alice", isOnline = true)
        val peer = UserProfile(userId = "u2", displayName = "Bob", handle = "bob", isOnline = true)
        val conv = Conversation(
            id = "c1",
            type = Conversation.TYPE_DIRECT,
            title = "Bob",
            members = listOf("u1", "u2"),
            lastMessageText = "Hey there!"
        )
        val sampleBmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)

        composeRule.setContent {
            AppTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReduceMotion provides false) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ChatsScreen(
                            currentUserId = "u1",
                            currentUserProfile = me,
                            conversationsState = UiState.Success(listOf(conv)),
                            peopleState = UiState.Success(listOf(me, peer)),
                            searchQuery = "",
                            selectedFilter = ChatFilter.ALL,
                            selectedConversationId = null,
                            onSearchQueryChange = {},
                            onSelectFilter = {},
                            onOpenConversation = {},
                            onStartDirectChat = {},
                            onCreateGroupChat = { _, _, _ -> }
                        )
                        PeopleScreen(
                            currentUserId = "u1",
                            currentUserProfile = me,
                            peopleState = UiState.Success(listOf(me, peer)),
                            searchQuery = "",
                            onSearchQueryChange = {},
                            onLookupPhone = { _, cb -> cb(null, null) },
                            onMessagePerson = {},
                            onCallPerson = { _, _ -> },
                            onViewProfile = {}
                        )
                        ProfileScreen(
                            userProfile = me,
                            privateUser = PrivateUser(userId = "u1"),
                            isBusy = false,
                            onSaveProfile = { _, _, _, _, _, _ -> },
                            onUpdatePrivacy = { _, _ -> },
                            onSignOut = {}
                        )
                        NotificationsScreen(
                            currentUserId = "u1",
                            conversations = listOf(conv),
                            people = listOf(me, peer),
                            callHistory = emptyList(),
                            blockedUserIds = emptySet(),
                            notificationsEnabled = true,
                            hasPhoneNotificationPermission = true,
                            inAppBannersEnabled = true,
                            showMessagePreviews = true,
                            vibrateEnabled = true,
                            onBack = {},
                            onOpenConversation = {},
                            onToggleMuteConversation = { _ -> },
                            onMarkAllRead = {},
                            onCallBack = { _, _ -> },
                            onToggleNotificationsEnabled = {},
                            onRequestNotificationPermission = {},
                            onToggleInAppBanners = {},
                            onToggleShowMessagePreviews = {},
                            onToggleVibrate = {}
                        )
                        NotificationHealthCheckScreen(
                            currentUserId = "u1",
                            onBack = {}
                        )
                        UserProfileDetailScreen(
                            profile = peer,
                            isBlocked = false,
                            onBack = {},
                            onStartChat = {},
                            onVoiceCall = {},
                            onVideoCall = {},
                            onToggleBlock = {}
                        )
                        UniversDrawerContent(
                            currentUserProfile = me,
                            userEmailOrPhone = "+919876543210",
                            onToggleNightMode = {},
                            onNewGroupClick = {},
                            onContactsClick = {},
                            onCallsClick = {},
                            onSavedMessagesClick = {},
                            onSettingsClick = {},
                            onSignOutClick = {}
                        )
                        CallHostOverlay(
                            currentUserId = "u1",
                            incomingCall = null,
                            callState = ActiveCallUiState(),
                            onAcceptIncoming = {},
                            onDeclineIncoming = {},
                            onHangUp = {},
                            onToggleMute = {},
                            onToggleSpeaker = {},
                            onToggleCamera = {},
                            onSwitchCamera = {},
                            onCycleQuality = {},
                            onSetMinimized = {},
                            onAttachLocalRenderer = {},
                            onDetachLocalRenderer = {},
                            onAttachRemoteRenderer = {},
                            onDetachRemoteRenderer = {}
                        )
                        PhotoLightboxDialog(
                            bitmap = sampleBmp,
                            senderName = "Bob",
                            caption = "Test",
                            onDismiss = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }
}
