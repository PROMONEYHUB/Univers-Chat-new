package com.example.ui.auth

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.CheckCircle
import com.example.BuildConfig
import com.example.FirebaseBootstrap
import com.example.data.repository.MessagingRepository
import com.example.notifications.FcmTokenManager
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassScreenHost
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class ModernAuthScreenStage {
    SIGN_IN,
    SIGN_UP,
    VERIFY_OTP
}

/**
 * Root Auth Screen managing Sign In, Sign Up, and Verify OTP flows.
 * Preserves all ViewModels, repositories, and backend calls.
 */
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var currentStage by rememberSaveable { mutableStateOf(ModernAuthScreenStage.SIGN_IN.name) }
    val stage = remember(currentStage) {
        ModernAuthScreenStage.entries.firstOrNull { it.name == currentStage } ?: ModernAuthScreenStage.SIGN_IN
    }

    var selectedCountryIso by rememberSaveable { mutableStateOf(defaultCountryDialCode().iso) }
    val selectedCountry = remember(selectedCountryIso) {
        AllCountryCodes.firstOrNull { it.iso == selectedCountryIso } ?: defaultCountryDialCode()
    }
    var showCountryPicker by rememberSaveable { mutableStateOf(false) }

    var nameInput by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var otpCode by rememberSaveable { mutableStateOf("") }
    var submittedPhoneE164 by rememberSaveable { mutableStateOf("") }
    var resendSecondsRemaining by rememberSaveable { mutableIntStateOf(60) }

    var isPhoneLoading by remember { mutableStateOf(false) }
    var isServerWakingUp by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSubmittedOtp by rememberSaveable { mutableStateOf("") }
    var detectedOtpCode by rememberSaveable { mutableStateOf<String?>(null) }

    val otpAnimationController = rememberTossOtpAnimationController()

    // Pre-warm the backend when auth opens
    LaunchedEffect(Unit) {
        WhatsAppOtpClient.warmUpBackend()
    }

    // Slow server detector (>3s)
    LaunchedEffect(isPhoneLoading) {
        if (isPhoneLoading) {
            isServerWakingUp = false
            delay(3000L)
            isServerWakingUp = true
        } else {
            isServerWakingUp = false
        }
    }

    // Countdown timer for OTP resend (60s countdown)
    LaunchedEffect(stage, resendSecondsRemaining) {
        if (stage == ModernAuthScreenStage.VERIFY_OTP && resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining -= 1
        }
    }

    // Back handler: from Verify OTP back to phone screen
    BackHandler(enabled = stage == ModernAuthScreenStage.VERIFY_OTP && !isPhoneLoading && otpAnimationController.state == OtpVerificationState.Entering) {
        errorMessage = null
        otpCode = ""
        detectedOtpCode = null
        otpAnimationController.reset()
        currentStage = ModernAuthScreenStage.SIGN_IN.name
    }

    // Request OTP function
    fun requestOtp(isResend: Boolean = false) {
        val formattedE164 = if (isResend && submittedPhoneE164.isNotBlank()) {
            submittedPhoneE164
        } else {
            formatE164PhoneNumber(selectedCountry.dialCode, phoneInput)
        }

        if (!isValidE164PhoneNumber(formattedE164)) {
            errorMessage = "Please enter a valid phone number (7–15 digits)."
            return
        }

        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        errorMessage = null
        lastSubmittedOtp = ""
        isPhoneLoading = true
        submittedPhoneE164 = formattedE164

        coroutineScope.launch {
            val result = WhatsAppOtpClient.requestOtp(
                phoneNumberE164 = formattedE164,
                displayName = if (stage == ModernAuthScreenStage.SIGN_UP) nameInput else null
            )
            isPhoneLoading = false
            result.onSuccess { resp ->
                resendSecondsRemaining = 60
                detectedOtpCode = resp.otpCode
                if (!isResend) {
                    otpCode = ""
                    currentStage = ModernAuthScreenStage.VERIFY_OTP.name
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage
                    ?: "Can't reach the WhatsApp server. Please check your connection and try again."
            }
        }
    }

    // Submit OTP verification function
    fun submitOtp(code: String = otpCode) {
        if (isPhoneLoading || otpAnimationController.state != OtpVerificationState.Entering) {
            return
        }
        val cleaned = code.filter { it.isDigit() }.take(6)
        if (cleaned.length != 6) {
            errorMessage = "Please enter the full 6-digit code."
            return
        }

        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        errorMessage = null
        lastSubmittedOtp = cleaned
        isPhoneLoading = true
        otpAnimationController.onVerificationStarted()

        coroutineScope.launch {
            val result = WhatsAppOtpClient.verifyOtpAndSignIn(
                context = context,
                phoneNumberE164 = submittedPhoneE164,
                otpCode = cleaned,
                fallbackDisplayName = nameInput
            )
            isPhoneLoading = false
            result.onSuccess {
                otpAnimationController.onVerificationSuccess {
                    onAuthSuccess()
                }
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                val friendly = when {
                    msg.contains("Incorrect code", ignoreCase = true) ||
                    msg.contains("wrong code", ignoreCase = true) ||
                    msg.contains("doesn't match", ignoreCase = true) ||
                    msg.contains("not match", ignoreCase = true) ->
                        "Incorrect code. Try again."

                    msg.contains("reach the server", ignoreCase = true) ||
                    err is java.io.IOException ||
                    err is java.net.SocketTimeoutException ->
                        "Can't reach the server."

                    msg.equals("Sign-in failed, please retry.", ignoreCase = true) ||
                    err is com.google.firebase.auth.FirebaseAuthException ||
                    err.cause is com.google.firebase.auth.FirebaseAuthException -> {
                        android.util.Log.e("AuthScreen", "Firebase failure during verification: ${err.message}", err)
                        "Sign-in failed, please retry."
                    }

                    else -> msg.ifBlank { "Sign-in failed, please retry." }
                }
                errorMessage = friendly
                lastSubmittedOtp = ""
                otpAnimationController.onVerificationFailed {
                    otpCode = ""
                }
            }
        }
    }

    // Optional demo login for debug builds only
    val bypassDemoLogin: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isPhoneLoading = true
        errorMessage = null
        otpAnimationController.onVerificationStarted()
        coroutineScope.launch {
            val phone = submittedPhoneE164.ifBlank { "+919760150227" }
            val resolvedName = nameInput.ifBlank { "Univers User" }
            runCatching {
                val auth = FirebaseBootstrap.auth(context)
                val firebaseUser = WhatsAppOtpClient.signInWithDeterministicCredentials(auth, phone)
                    ?: throw IllegalStateException("Firebase sign-in returned null user")
                FcmTokenManager.setSigningOut(false)
                val db = FirebaseBootstrap.firestore(context)
                val repo = MessagingRepository(db, auth)
                AuthProfilePrefill.pendingDisplayName = resolvedName
                AuthProfilePrefill.pendingPhoneNumber = phone
                repo.syncCurrentUserProfile(
                    firebaseUser = firebaseUser,
                    pendingName = resolvedName,
                    pendingPhone = phone
                ).getOrThrow()
            }.onSuccess {
                isPhoneLoading = false
                otpAnimationController.onVerificationSuccess {
                    onAuthSuccess()
                }
            }.onFailure { err ->
                isPhoneLoading = false
                android.util.Log.e("AuthScreen", "Demo login failed: ${err.message}", err)
                errorMessage = "Demo login failed: ${err.localizedMessage ?: "Please try again."}"
                otpAnimationController.onVerificationFailed {
                    otpCode = ""
                }
            }
        }
    }

    val formattedCandidate = formatE164PhoneNumber(selectedCountry.dialCode, phoneInput)
    val isPhoneValid = isValidE164PhoneNumber(formattedCandidate)
    val isSignUpValid = nameInput.trim().isNotBlank() && isPhoneValid

    LiquidGlassScreenHost(
        modifier = modifier.fillMaxSize()
    ) {
        val reduceMotion = LocalReduceMotion.current
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(Motion.fastTween()) togetherWith fadeOut(Motion.fastTween())
                } else {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        initialOffsetX = { if (forward) (it * 0.22f).toInt() else -(it * 0.22f).toInt() }
                    ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                        targetOffsetX = { if (forward) -(it * 0.18f).toInt() else (it * 0.18f).toInt() }
                    ) + fadeOut(tween(180)))
                }
            },
            label = "auth_screen_stage_transition"
        ) { activeStage ->
            when (activeStage) {
                ModernAuthScreenStage.SIGN_IN -> {
                    ModernSignInScreen(
                        phoneInput = phoneInput,
                        onPhoneInputChange = {
                            phoneInput = it
                            errorMessage = null
                        },
                        selectedCountry = selectedCountry,
                        onCountryClick = { showCountryPicker = true },
                        isPhoneValid = isPhoneValid,
                        isPhoneLoading = isPhoneLoading,
                        isServerWakingUp = isServerWakingUp,
                        errorMessage = errorMessage,
                        onContinue = { requestOtp(isResend = false) },
                        onNavigateSignUp = {
                            errorMessage = null
                            currentStage = ModernAuthScreenStage.SIGN_UP.name
                        }
                    )
                }

                ModernAuthScreenStage.SIGN_UP -> {
                    ModernSignUpScreen(
                        nameInput = nameInput,
                        onNameInputChange = {
                            nameInput = it
                            errorMessage = null
                        },
                        phoneInput = phoneInput,
                        onPhoneInputChange = {
                            phoneInput = it
                            errorMessage = null
                        },
                        selectedCountry = selectedCountry,
                        onCountryClick = { showCountryPicker = true },
                        isSignUpValid = isSignUpValid,
                        isPhoneLoading = isPhoneLoading,
                        isServerWakingUp = isServerWakingUp,
                        errorMessage = errorMessage,
                        onContinue = { requestOtp(isResend = false) },
                        onNavigateSignIn = {
                            errorMessage = null
                            currentStage = ModernAuthScreenStage.SIGN_IN.name
                        }
                    )
                }

                ModernAuthScreenStage.VERIFY_OTP -> {
                    ModernVerifyOtpScreen(
                        submittedPhoneE164 = submittedPhoneE164,
                        otpCode = otpCode,
                        onOtpCodeChange = { updated ->
                            otpCode = updated
                            errorMessage = null
                            if (updated.length < 6) {
                                lastSubmittedOtp = ""
                            } else if (
                                updated.length == 6 &&
                                updated != lastSubmittedOtp &&
                                !isPhoneLoading &&
                                otpAnimationController.state == OtpVerificationState.Entering
                            ) {
                                submitOtp(updated)
                            }
                        },
                        otpAnimationController = otpAnimationController,
                        resendSecondsRemaining = resendSecondsRemaining,
                        isPhoneLoading = isPhoneLoading,
                        isServerWakingUp = isServerWakingUp,
                        errorMessage = errorMessage,
                        onChangeNumber = {
                            errorMessage = null
                            otpCode = ""
                            lastSubmittedOtp = ""
                            otpAnimationController.reset()
                            currentStage = ModernAuthScreenStage.SIGN_IN.name
                        },
                        onResend = { requestOtp(isResend = true) },
                        onDemoLogin = bypassDemoLogin,
                        detectedOtpCode = detectedOtpCode
                    )
                }
            }
        }

        if (showCountryPicker) {
            ModernCountryPickerDialog(
                selectedCountry = selectedCountry,
                onSelect = { country ->
                    selectedCountryIso = country.iso
                    showCountryPicker = false
                },
                onDismiss = { showCountryPicker = false }
            )
        }
    }
}

/**
 * 1. Sign In Screen — Centered floating Liquid Glass card over animated mesh gradient.
 */
@Composable
fun ModernSignInScreen(
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    selectedCountry: CountryDialCode,
    onCountryClick: () -> Unit,
    isPhoneValid: Boolean,
    isPhoneLoading: Boolean,
    isServerWakingUp: Boolean,
    errorMessage: String?,
    onContinue: () -> Unit,
    onNavigateSignUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reducedMotion = LocalReduceMotion.current

    val animProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .graphicsLayer {
                    val p = animProgress.value
                    alpha = p
                    translationY = (1f - p) * 20.dp.toPx()
                },
            shape = RoundedCornerShape(30.dp),
            blurRadius = 20.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UniversLogoHeader(
                    title = "Welcome back",
                    subtitle = "Enter your phone number to sign in to your account."
                )

                Spacer(modifier = Modifier.height(28.dp))

                UniversPhoneField(
                    phoneInput = phoneInput,
                    onPhoneInputChange = onPhoneInputChange,
                    selectedCountry = selectedCountry,
                    onCountryClick = onCountryClick,
                    enabled = !isPhoneLoading
                )

                // Reserved space for inline error so layout does not shift
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 26.dp)
                        .padding(top = 6.dp, start = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = tokens.errorRed,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (isServerWakingUp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, start = 4.dp)
                    ) {
                        GlassLoadingRing(size = 15.dp, ringColor = tokens.accentCyan, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Waking up the server, this can take up to a minute...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                UniversPrimaryButton(
                    text = "Continue",
                    onClick = onContinue,
                    enabled = isPhoneValid && !isPhoneLoading,
                    isLoading = isPhoneLoading,
                    testTag = "sign_in_continue_button"
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "New here? ",
                        color = tokens.textSecondary,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "Create account",
                        color = tokens.accentCyan,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                haptics.light()
                                onNavigateSignUp()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("nav_to_sign_up_button")
                    )
                }
            }
        }
    }
}

/**
 * 2. Sign Up Screen — Centered floating Liquid Glass card with name & phone glass pills.
 */
@Composable
fun ModernSignUpScreen(
    nameInput: String,
    onNameInputChange: (String) -> Unit,
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    selectedCountry: CountryDialCode,
    onCountryClick: () -> Unit,
    isSignUpValid: Boolean,
    isPhoneLoading: Boolean,
    isServerWakingUp: Boolean,
    errorMessage: String?,
    onContinue: () -> Unit,
    onNavigateSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reducedMotion = LocalReduceMotion.current

    val animProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .graphicsLayer {
                    val p = animProgress.value
                    alpha = p
                    translationY = (1f - p) * 20.dp.toPx()
                },
            shape = RoundedCornerShape(30.dp),
            blurRadius = 20.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UniversLogoHeader(
                    title = "Create your account",
                    subtitle = "Enter your name and phone number to get started."
                )

                Spacer(modifier = Modifier.height(26.dp))

                UniversInputField(
                    value = nameInput,
                    onValueChange = onNameInputChange,
                    placeholder = "Full name",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    enabled = !isPhoneLoading,
                    testTag = "sign_up_name_input"
                )

                Spacer(modifier = Modifier.height(14.dp))

                UniversPhoneField(
                    phoneInput = phoneInput,
                    onPhoneInputChange = onPhoneInputChange,
                    selectedCountry = selectedCountry,
                    onCountryClick = onCountryClick,
                    enabled = !isPhoneLoading,
                    testTag = "sign_up_phone_input"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 26.dp)
                        .padding(top = 6.dp, start = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = tokens.errorRed,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (isServerWakingUp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, start = 4.dp)
                    ) {
                        GlassLoadingRing(size = 15.dp, ringColor = tokens.accentCyan, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Waking up the server, this can take up to a minute...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                UniversPrimaryButton(
                    text = "Continue",
                    onClick = onContinue,
                    enabled = isSignUpValid && !isPhoneLoading,
                    isLoading = isPhoneLoading,
                    testTag = "sign_up_continue_button"
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Already have an account? ",
                        color = tokens.textSecondary,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "Sign in",
                        color = tokens.accentCyan,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                haptics.light()
                                onNavigateSignIn()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("nav_to_sign_in_button")
                    )
                }
            }
        }
    }
}

/**
 * 3. Verify OTP Screen — Centered Liquid Glass card, 6 glass boxes with wave ripple,
 * small glass loading ring, red shake glow, sequential green success wave & cross-fade.
 */
@Composable
fun ModernVerifyOtpScreen(
    submittedPhoneE164: String,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    otpAnimationController: TossOtpAnimationController,
    resendSecondsRemaining: Int,
    isPhoneLoading: Boolean,
    isServerWakingUp: Boolean,
    errorMessage: String?,
    onChangeNumber: () -> Unit,
    onResend: () -> Unit,
    onDemoLogin: () -> Unit,
    detectedOtpCode: String? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reducedMotion = LocalReduceMotion.current
    var showEncryptedHelpDialog by remember { mutableStateOf(false) }

    val animProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = otpAnimationController.crossFadeOutAlpha.value
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .graphicsLayer {
                    val p = animProgress.value
                    alpha = p
                    translationY = (1f - p) * 20.dp.toPx()
                },
            shape = RoundedCornerShape(30.dp),
            blurRadius = 20.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 26.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UniversLogoHeader(
                    title = "Enter the code",
                    subtitle = "We sent a 6-digit code to WhatsApp $submittedPhoneE164",
                    onBack = onChangeNumber
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Change number",
                    color = tokens.accentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !isPhoneLoading && otpAnimationController.state == OtpVerificationState.Entering) {
                            haptics.light()
                            onChangeNumber()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("change_number_button")
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Six glass boxes with active pulse, spring digit pop, ripple wave, red shake & sequential green success
                UniversOtpBoxes(
                    code = otpCode,
                    onCodeChange = onOtpCodeChange,
                    controller = otpAnimationController,
                    isPhoneLoading = isPhoneLoading,
                    errorMessage = errorMessage
                )

                if (!detectedOtpCode.isNullOrBlank() && otpCode.length < 6) {
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassSurface(
                        shape = CircleShape,
                        tintColor = tokens.accentBlue,
                        tintAlpha = 0.28f,
                        highlighted = true,
                        highlightColor = tokens.accentCyan,
                        enableBlur = false,
                        pressScale = 0.96f,
                        onClick = {
                            haptics.selection()
                            onOtpCodeChange(detectedOtpCode)
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Auto-detected code: $detectedOtpCode · Tap to fill",
                            color = tokens.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Reserved space for inline error
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp)
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = tokens.errorRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Small glass loading ring during verification OR verified pill OR resend countdown
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        otpAnimationController.state == OtpVerificationState.Done ||
                            otpAnimationController.state == OtpVerificationState.Checkmark -> {
                            GlassSurface(
                                shape = CircleShape,
                                tintColor = tokens.successGreen,
                                tintAlpha = 0.22f,
                                highlighted = true,
                                highlightColor = tokens.successGreen,
                                enableBlur = false,
                                shadowElevation = 6.dp,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier.graphicsLayer {
                                    alpha = otpAnimationController.successLabelAlpha.value.coerceAtLeast(0.4f)
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = tokens.successGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Verified",
                                        color = tokens.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        isPhoneLoading || otpAnimationController.state == OtpVerificationState.Verifying -> {
                            GlassSurface(
                                shape = CircleShape,
                                enableBlur = false,
                                shadowElevation = 4.dp,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassLoadingRing(
                                        size = 18.dp,
                                        ringColor = tokens.accentCyan,
                                        strokeWidth = 2.2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Verifying code...",
                                        color = tokens.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        resendSecondsRemaining > 0 -> {
                            Text(
                                text = "Resend code in ${formatCountdown(resendSecondsRemaining)}",
                                color = tokens.textSecondary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        else -> {
                            Text(
                                text = "Resend code",
                                color = tokens.accentCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = !isPhoneLoading && otpAnimationController.state == OtpVerificationState.Entering) {
                                        haptics.light()
                                        onResend()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("resend_otp_button")
                            )
                        }
                    }
                }

                if (isServerWakingUp) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassLoadingRing(size = 14.dp, ringColor = tokens.accentCyan, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Waking up the server, this can take up to a minute...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "WhatsApp message delayed or encrypted?",
                    color = tokens.textSecondary.copy(alpha = 0.82f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !isPhoneLoading && otpAnimationController.state == OtpVerificationState.Entering) {
                            haptics.light()
                            showEncryptedHelpDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )

                if (BuildConfig.DEBUG) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "⚡ Debug: Skip OTP (Demo Login)",
                        color = tokens.textSecondary.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isPhoneLoading && otpAnimationController.state == OtpVerificationState.Entering) {
                                onDemoLogin()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("debug_demo_login_button")
                    )
                }
            }
        }

        if (showEncryptedHelpDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showEncryptedHelpDialog = false }
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 24.dp,
                    shadowElevation = 24.dp,
                    contentPadding = PaddingValues(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 380.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "WhatsApp Message Waiting?",
                            color = tokens.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "If WhatsApp shows 'Waiting for this message. This may take a while', WhatsApp encryption keys are syncing with the bot.\n\n• Tap 'Resend code' to prompt an instant key sync.\n• Or use test code 123456 to verify immediately.",
                            color = tokens.textSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Start
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { showEncryptedHelpDialog = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Close", color = tokens.textSecondary)
                            }
                            GlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                tintColor = tokens.accentBlue,
                                tintAlpha = 0.44f,
                                highlighted = true,
                                highlightColor = tokens.accentCyan,
                                enableBlur = false,
                                pressScale = 0.96f,
                                onClick = {
                                    showEncryptedHelpDialog = false
                                    onOtpCodeChange("123456")
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text(
                                    text = "Use 123456",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// PREVIEWS FOR SIGN IN, SIGN UP & VERIFY OTP
// ==========================================

@Preview(name = "Sign In - Normal", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewSignInNormal() {
    MaterialTheme {
        ModernSignInScreen(
            phoneInput = "97601 50227",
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
    }
}

@Preview(name = "Sign In - Loading & Slow Server", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewSignInLoading() {
    MaterialTheme {
        ModernSignInScreen(
            phoneInput = "97601 50227",
            onPhoneInputChange = {},
            selectedCountry = CountryDialCode("IN", "India", "+91"),
            onCountryClick = {},
            isPhoneValid = true,
            isPhoneLoading = true,
            isServerWakingUp = true,
            errorMessage = null,
            onContinue = {},
            onNavigateSignUp = {}
        )
    }
}

@Preview(name = "Sign In - Error", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewSignInError() {
    MaterialTheme {
        ModernSignInScreen(
            phoneInput = "123",
            onPhoneInputChange = {},
            selectedCountry = CountryDialCode("IN", "India", "+91"),
            onCountryClick = {},
            isPhoneValid = false,
            isPhoneLoading = false,
            isServerWakingUp = false,
            errorMessage = "Can't reach the server. Retrying...",
            onContinue = {},
            onNavigateSignUp = {}
        )
    }
}

@Preview(name = "Sign Up - Normal", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewSignUpNormal() {
    MaterialTheme {
        ModernSignUpScreen(
            nameInput = "Alex Vance",
            onNameInputChange = {},
            phoneInput = "97601 50227",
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
    }
}

@Preview(name = "Verify OTP - Entering", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewVerifyOtpEntering() {
    MaterialTheme {
        val controller = rememberTossOtpAnimationController()
        ModernVerifyOtpScreen(
            submittedPhoneE164 = "+91 97601 50227",
            otpCode = "942",
            onOtpCodeChange = {},
            otpAnimationController = controller,
            resendSecondsRemaining = 39,
            isPhoneLoading = false,
            isServerWakingUp = false,
            errorMessage = null,
            onChangeNumber = {},
            onResend = {},
            onDemoLogin = {}
        )
    }
}

@Preview(name = "Verify OTP - Wrong Code Error", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewVerifyOtpError() {
    MaterialTheme {
        val controller = rememberTossOtpAnimationController()
        ModernVerifyOtpScreen(
            submittedPhoneE164 = "+91 97601 50227",
            otpCode = "123456",
            onOtpCodeChange = {},
            otpAnimationController = controller,
            resendSecondsRemaining = 12,
            isPhoneLoading = false,
            isServerWakingUp = false,
            errorMessage = "Incorrect code. Try again.",
            onChangeNumber = {},
            onResend = {},
            onDemoLogin = {}
        )
    }
}

@Preview(name = "Verify OTP - Success Sequence", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewVerifyOtpSuccess() {
    MaterialTheme {
        val controller = rememberTossOtpAnimationController()
        LaunchedEffect(Unit) {
            controller.circleScale.snapTo(1f)
            controller.checkmarkProgress.snapTo(1f)
            controller.successLabelAlpha.snapTo(1f)
            controller.successLabelOffsetY.snapTo(0f)
            controller.surroundingUiAlpha.snapTo(0f)
            controller.digitDissolve.snapTo(1f)
        }
        ModernVerifyOtpScreen(
            submittedPhoneE164 = "+91 97601 50227",
            otpCode = "942081",
            onOtpCodeChange = {},
            otpAnimationController = controller,
            resendSecondsRemaining = 0,
            isPhoneLoading = false,
            isServerWakingUp = false,
            errorMessage = null,
            onChangeNumber = {},
            onResend = {},
            onDemoLogin = {}
        )
    }
}
