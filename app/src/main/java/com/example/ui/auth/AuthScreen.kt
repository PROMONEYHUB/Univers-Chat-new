package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.PulseChatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthStep {
    HERO,
    PHONE,
    CODE
}

private val HeroBackground = Color(0xFF000000)
private val HeroPrimaryText = Color(0xFFFFFFFF)
private val HeroSecondaryText = Color(0xFF9A9A9A)

private fun isNetworkOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Single unified auth flow:
 * Hero -> Phone -> Code -> (MainActivity routes new users to ProfileSetup, existing users to Chats).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberMotionHaptics()
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current

    var currentStepName by rememberSaveable { mutableStateOf(AuthStep.HERO.name) }
    val step = remember(currentStepName) {
        AuthStep.entries.firstOrNull { it.name == currentStepName } ?: AuthStep.HERO
    }

    val initialCountryIso = remember {
        PhoneNumberHelper.resolveDefaultCountryDialCode(context).iso
    }
    var selectedCountryIso by rememberSaveable { mutableStateOf(initialCountryIso) }
    val selectedCountry = remember(selectedCountryIso) {
        AllCountryCodes.firstOrNull { it.iso == selectedCountryIso }
            ?: PhoneNumberHelper.resolveDefaultCountryDialCode(context)
    }
    var showCountryPicker by rememberSaveable { mutableStateOf(false) }

    var phoneInput by rememberSaveable { mutableStateOf("") }
    var otpCode by rememberSaveable { mutableStateOf("") }
    var submittedPhoneE164 by rememberSaveable { mutableStateOf("") }
    var resendSecondsRemaining by rememberSaveable { mutableIntStateOf(30) }

    var isPhoneLoading by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSubmittedOtp by rememberSaveable { mutableStateOf("") }
    var legalSheetDoc by rememberSaveable { mutableStateOf<LegalDocumentType?>(null) }

    val otpAnimationController = rememberTossOtpAnimationController()

    LaunchedEffect(Unit) {
        WhatsAppOtpClient.warmUpBackend()
    }

    // 30-second countdown timer on Code screen
    LaunchedEffect(step, resendSecondsRemaining) {
        if (step == AuthStep.CODE && resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining -= 1
        }
    }

    BackHandler(enabled = step == AuthStep.PHONE && !isPhoneLoading) {
        errorMessage = null
        currentStepName = AuthStep.HERO.name
    }

    BackHandler(
        enabled = step == AuthStep.CODE &&
            !isPhoneLoading &&
            otpAnimationController.state == OtpVerificationState.Entering
    ) {
        errorMessage = null
        otpCode = ""
        lastSubmittedOtp = ""
        otpAnimationController.reset()
        currentStepName = AuthStep.PHONE.name
    }

    fun requestOtp(isResend: Boolean = false) {
        if (isPhoneLoading) return

        val targetE164 = if (isResend && submittedPhoneE164.isNotBlank()) {
            submittedPhoneE164
        } else {
            if (!PhoneNumberHelper.isValidPhoneNumber(selectedCountry.iso, phoneInput)) {
                errorMessage = "Check the number and try again"
                return
            }
            PhoneNumberHelper.toE164(selectedCountry.iso, selectedCountry.dialCode, phoneInput)
        }

        if (!isValidE164PhoneNumber(targetE164)) {
            errorMessage = "Check the number and try again"
            return
        }

        if (!isNetworkOnline(context)) {
            errorMessage = "No internet connection"
            return
        }

        haptics.medium()
        errorMessage = null
        lastSubmittedOtp = ""
        isPhoneLoading = true
        submittedPhoneE164 = targetE164

        coroutineScope.launch {
            val result = WhatsAppOtpClient.requestOtp(
                phoneNumberE164 = targetE164,
                displayName = null
            )
            isPhoneLoading = false
            result.onSuccess {
                resendSecondsRemaining = 30
                if (!isResend) {
                    otpCode = ""
                    otpAnimationController.reset()
                    currentStepName = AuthStep.CODE.name
                }
            }.onFailure { err ->
                val raw = err.message.orEmpty()
                errorMessage = when {
                    !isNetworkOnline(context) ||
                        err is java.io.IOException ||
                        err is java.net.SocketTimeoutException ||
                        err is java.net.UnknownHostException ->
                        "No internet connection"
                    raw.contains("too many", ignoreCase = true) ||
                        raw.contains("rate", ignoreCase = true) ->
                        "Too many attempts. Wait a minute and try again"
                    else ->
                        "Check the number and try again"
                }
            }
        }
    }

    fun submitOtp(code: String = otpCode) {
        if (isPhoneLoading || otpAnimationController.state != OtpVerificationState.Entering) {
            return
        }
        val cleaned = code.filter { it.isDigit() }.take(6)
        if (cleaned.length != 6) return

        val effectivePhone = submittedPhoneE164.ifBlank {
            PhoneNumberHelper.toE164(selectedCountry.iso, selectedCountry.dialCode, phoneInput)
        }
        if (!isValidE164PhoneNumber(effectivePhone)) {
            errorMessage = "Check the number and try again"
            return
        }

        if (!isNetworkOnline(context)) {
            errorMessage = "No internet connection"
            return
        }

        haptics.light()
        errorMessage = null
        lastSubmittedOtp = cleaned
        isPhoneLoading = true
        otpAnimationController.onVerificationStarted()

        coroutineScope.launch {
            val result = WhatsAppOtpClient.verifyOtpAndSignIn(
                context = context,
                phoneNumberE164 = effectivePhone,
                otpCode = cleaned,
                fallbackDisplayName = null
            )
            isPhoneLoading = false
            result.onSuccess {
                otpAnimationController.onVerificationSuccess {
                    onAuthSuccess()
                }
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                val isNetworkIssue = !isNetworkOnline(context) ||
                    msg.contains("reach the server", ignoreCase = true) ||
                    err is java.io.IOException ||
                    err is java.net.SocketTimeoutException ||
                    err is java.net.UnknownHostException

                val friendly = when {
                    isNetworkIssue -> "No internet connection"
                    msg.contains("Incorrect code", ignoreCase = true) ||
                        msg.contains("wrong code", ignoreCase = true) ||
                        msg.contains("doesn't match", ignoreCase = true) ||
                        msg.contains("not match", ignoreCase = true) ||
                        msg.contains("invalid", ignoreCase = true) ||
                        msg.contains("expired", ignoreCase = true) ->
                        "Incorrect code. Try again."
                    else -> "Could not verify code. Try again."
                }
                errorMessage = friendly
                lastSubmittedOtp = ""
                otpAnimationController.onVerificationFailed {
                    otpCode = ""
                }
            }
        }
    }

    val isPhoneValid = remember(selectedCountry.iso, phoneInput) {
        PhoneNumberHelper.isValidPhoneNumber(selectedCountry.iso, phoneInput)
    }
    val slideOffsetPx = remember(density) { with(density) { 30.dp.roundToPx() } }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(Motion.fastTween()) togetherWith fadeOut(Motion.fastTween())
                } else {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(
                        animationSpec = tween(250, easing = FastOutSlowInEasing),
                        initialOffsetX = { if (forward) slideOffsetPx else -slideOffsetPx }
                    ) + fadeIn(tween(250, easing = FastOutSlowInEasing))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(250, easing = FastOutSlowInEasing),
                        targetOffsetX = { if (forward) -slideOffsetPx else slideOffsetPx }
                    ) + fadeOut(tween(250, easing = FastOutSlowInEasing)))
                }
            },
            label = "auth_flow_transition"
        ) { activeStep ->
            when (activeStep) {
                AuthStep.HERO -> {
                    AuthHeroScreen(
                        onStartMessaging = {
                            errorMessage = null
                            currentStepName = AuthStep.PHONE.name
                        },
                        onOpenTerms = { legalSheetDoc = LegalDocumentType.TERMS },
                        onOpenPrivacy = { legalSheetDoc = LegalDocumentType.PRIVACY },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )
                }

                AuthStep.PHONE -> {
                    AuthPhoneScreen(
                        phoneInput = phoneInput,
                        onPhoneInputChange = {
                            phoneInput = it
                            errorMessage = null
                        },
                        selectedCountry = selectedCountry,
                        onInternationalCountryDetected = { detectedCountry, nationalDigits ->
                            selectedCountryIso = detectedCountry.iso
                            phoneInput = nationalDigits
                            errorMessage = null
                        },
                        onCountryClick = { showCountryPicker = true },
                        isPhoneValid = isPhoneValid,
                        isLoading = isPhoneLoading,
                        errorMessage = errorMessage,
                        onContinue = { requestOtp(isResend = false) },
                        onBack = {
                            errorMessage = null
                            currentStepName = AuthStep.HERO.name
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )
                }

                AuthStep.CODE -> {
                    AuthCodeScreen(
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
                        isLoading = isPhoneLoading,
                        errorMessage = errorMessage,
                        onBack = {
                            errorMessage = null
                            otpCode = ""
                            lastSubmittedOtp = ""
                            otpAnimationController.reset()
                            currentStepName = AuthStep.PHONE.name
                        },
                        onWrongNumber = {
                            errorMessage = null
                            otpCode = ""
                            lastSubmittedOtp = ""
                            otpAnimationController.reset()
                            currentStepName = AuthStep.PHONE.name
                        },
                        onResend = { requestOtp(isResend = true) },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent
                    )
                }
            }
        }
    }

    if (showCountryPicker) {
        AuthCountryPickerSheet(
            selectedCountry = selectedCountry,
            onSelect = { country ->
                selectedCountryIso = country.iso
                errorMessage = null
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }

    legalSheetDoc?.let { doc ->
        AuthLegalSheet(
            documentType = doc,
            onDismiss = { legalSheetDoc = null }
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.sharedAuthBrandMark(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    reduceMotion: Boolean
): Modifier {
    if (reduceMotion || sharedTransitionScope == null || animatedVisibilityScope == null) {
        return this
    }
    return with(sharedTransitionScope) {
        this@sharedAuthBrandMark.sharedElement(
            state = rememberSharedContentState(key = "auth_brand_mark"),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
        )
    }
}

/**
 * 1. Hero Screen — Architectural monochrome welcome adapting cleanly to Light, Dark, and OLED.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AuthHeroScreen(
    onStartMessaging: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current
    val isPreview = LocalInspectionMode.current
    val view = LocalView.current

    // Keep system bar icons legible against active Light / Dark / OLED theme canvas
    if (!view.isInEditMode) {
        val isDark = tokens.isDark
        DisposableEffect(view, isDark) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = !isDark
            controller?.isAppearanceLightNavigationBars = !isDark
            onDispose {}
        }
    }

    val runIntro = !reduceMotion && !isPreview && !AuthLaunchState.heroIntroCompleted
    val markDrawProgress = remember(runIntro) { Animatable(if (runIntro) 0f else 1f) }
    val nameAlphaProgress = remember(runIntro) { Animatable(if (runIntro) 0f else 1f) }
    val buttonSlideProgress = remember(runIntro) { Animatable(if (runIntro) 0f else 1f) }

    LaunchedEffect(runIntro) {
        if (runIntro) {
            markDrawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
            nameAlphaProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
            buttonSlideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
            AuthLaunchState.heroIntroCompleted = true
        }
    }

    val primaryTextColor = tokens.textPrimary
    val secondaryTextColor = tokens.textSecondary
    val cardSurface = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> tokens.surfaceElevated
        else -> Color(0xFFFFFFFF)
    }
    val iconWellColor = when {
        tokens.isOled -> Color(0xFF141414)
        tokens.isDark -> Color(0xFF242424)
        else -> Color(0xFFF2F2F2)
    }

    val legalText = remember(onOpenTerms, onOpenPrivacy, primaryTextColor) {
        val linkStyle = TextLinkStyles(
            style = SpanStyle(
                color = primaryTextColor,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline
            )
        )
        buildAnnotatedString {
            append("By continuing you accept our ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "terms",
                    styles = linkStyle,
                    linkInteractionListener = { onOpenTerms() }
                )
            ) {
                append("Terms")
            }
            append(" and ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "privacy",
                    styles = linkStyle,
                    linkInteractionListener = { onOpenPrivacy() }
                )
            ) {
                append("Privacy Policy")
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
    ) {
        val minHeight = maxHeight

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top minimal privacy badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(cardSurface)
                    .border(0.8.dp, tokens.borderArchitectural, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "END-TO-END ENCRYPTED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = secondaryTextColor
                )
            }

            // Center hero identity + structured feature highlights
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(vertical = 24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(26.dp))
                ) {
                    BrandMark(
                        size = 48.dp,
                        animateDrawIntro = false,
                        enableIdleFloat = markDrawProgress.value >= 0.99f,
                        drawProgressOverride = markDrawProgress.value,
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.sharedAuthBrandMark(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            reduceMotion = reduceMotion
                        )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        val p = nameAlphaProgress.value
                        alpha = p
                        translationY = (1f - p) * 10.dp.toPx()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.1).sp
                        ),
                        color = primaryTextColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Private messaging, built for clarity.",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily
                        ),
                        color = secondaryTextColor,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(34.dp))

                // Clean monochrome architectural capability card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                        .graphicsLayer {
                            val p = nameAlphaProgress.value
                            alpha = p
                            translationY = (1f - p) * 14.dp.toPx()
                        }
                ) {
                    HeroFeatureRow(
                        icon = Icons.Rounded.Bolt,
                        title = "Fast messaging",
                        subtitle = "Replies, threads, schedules & reminders",
                        iconWellColor = iconWellColor,
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor
                    )
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    HeroFeatureRow(
                        icon = Icons.Rounded.Call,
                        title = "Voice & video calls",
                        subtitle = "Crisp calls and live-waveform voice notes",
                        iconWellColor = iconWellColor,
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor
                    )
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    HeroFeatureRow(
                        icon = Icons.Rounded.Shield,
                        title = "Private by default",
                        subtitle = "Encrypted chats and optional device lock",
                        iconWellColor = iconWellColor,
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor
                    )
                }
            }

            // Bottom high-contrast action dock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(bottom = 8.dp)
                    .graphicsLayer {
                        val p = buttonSlideProgress.value
                        alpha = p
                        translationY = (1f - p) * 16.dp.toPx()
                    }
            ) {
                AuthContinueButton(
                    text = "Start messaging",
                    onClick = onStartMessaging,
                    enabled = true,
                    isLoading = false,
                    testTag = "hero_start_messaging_button"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = legalText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = secondaryTextColor,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag("hero_legal_caption")
                )
            }
        }
    }
}

@Composable
private fun HeroFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconWellColor: Color,
    primaryColor: Color,
    secondaryColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconWellColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = primaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 12.5.sp
                ),
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 2. Phone Screen — Country selector + auto-formatted phone input + Continue above keyboard.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AuthPhoneScreen(
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    selectedCountry: CountryDialCode,
    onInternationalCountryDetected: (CountryDialCode, String) -> Unit,
    onCountryClick: () -> Unit,
    isPhoneValid: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current
    val isPreview = LocalInspectionMode.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (!isPreview) {
            delay(260L)
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AuthStepTopBar(
            onBack = onBack,
            backEnabled = !isLoading,
            backContentDescription = "Back",
            brandMarkModifier = Modifier.sharedAuthBrandMark(
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                reduceMotion = reduceMotion
            )
        )

        val cardSurface = when {
            tokens.isOled -> Color(0xFF0A0A0A)
            tokens.isDark -> tokens.surfaceElevated
            else -> Color(0xFFFFFFFF)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cardSurface)
                        .border(0.8.dp, tokens.borderArchitectural, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "STEP 1 OF 2",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Your phone number",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = tokens.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "We will send a 6-digit verification code to your WhatsApp.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily
                    ),
                    color = tokens.textSecondary
                )

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AuthCountryRow(
                        selectedCountry = selectedCountry,
                        onClick = onCountryClick,
                        enabled = !isLoading
                    )

                    AuthPhoneNumberField(
                        phoneInput = phoneInput,
                        onPhoneInputChange = onPhoneInputChange,
                        selectedCountry = selectedCountry,
                        onInternationalCountryDetected = onInternationalCountryDetected,
                        onSubmit = {
                            if (isPhoneValid && !isLoading) onContinue()
                        },
                        focusRequester = focusRequester,
                        enabled = !isLoading,
                        isError = errorMessage != null
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp)
                        .padding(top = 10.dp, start = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.errorRed,
                            modifier = Modifier.testTag("phone_error_text")
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AuthContinueButton(
                text = "Continue",
                onClick = onContinue,
                enabled = isPhoneValid && !isLoading,
                isLoading = isLoading,
                modifier = Modifier.widthIn(max = 440.dp),
                testTag = "phone_continue_button"
            )
        }
    }
}

/**
 * 3. Code Screen — 6 boxes (48x56dp), 0:30 resend countdown, "Wrong number?",
 * "Did not get the code?" bottom sheet, 250ms 3-shake on wrong code, 30ms green wave on success.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AuthCodeScreen(
    submittedPhoneE164: String,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    otpAnimationController: TossOtpAnimationController,
    resendSecondsRemaining: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onWrongNumber: () -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current
    val isPreview = LocalInspectionMode.current
    val haptics = rememberMotionHaptics()
    val keyboardController = LocalSoftwareKeyboardController.current
    var showHelpSheet by rememberSaveable { mutableStateOf(false) }

    val formattedPhone = remember(submittedPhoneE164) {
        PhoneNumberHelper.formatInternationalDisplay(submittedPhoneE164)
    }

    LaunchedEffect(Unit) {
        if (!isPreview) {
            delay(260L)
            runCatching {
                otpAnimationController.focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    val isEntering = otpAnimationController.state == OtpVerificationState.Entering && !isLoading
    val cardSurface = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> tokens.surfaceElevated
        else -> Color(0xFFFFFFFF)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
            .graphicsLayer {
                alpha = otpAnimationController.crossFadeOutAlpha.value
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AuthStepTopBar(
            onBack = onBack,
            backEnabled = isEntering,
            backContentDescription = "Back",
            brandMarkModifier = Modifier.sharedAuthBrandMark(
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                reduceMotion = reduceMotion
            )
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cardSurface)
                        .border(0.8.dp, tokens.borderArchitectural, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "STEP 2 OF 2",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Enter the code",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = tokens.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "We sent it to WhatsApp $formattedPhone",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily
                    ),
                    color = tokens.textSecondary
                )

                TextButton(
                    onClick = {
                        haptics.light()
                        onWrongNumber()
                    },
                    enabled = isEntering,
                    modifier = Modifier.testTag("wrong_number_button")
                ) {
                    Text(
                        text = "Wrong number?",
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 20.dp)
                ) {
                    UniversOtpBoxes(
                        code = otpCode,
                        onCodeChange = onOtpCodeChange,
                        controller = otpAnimationController,
                        isPhoneLoading = isLoading,
                        errorMessage = errorMessage
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp)
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.errorRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("otp_error_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (resendSecondsRemaining > 0) {
                        Text(
                            text = "Resend code in ${formatCountdown(resendSecondsRemaining)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = tokens.textSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        TextButton(
                            onClick = {
                                haptics.light()
                                onResend()
                            },
                            enabled = isEntering,
                            modifier = Modifier.testTag("resend_otp_button")
                        ) {
                            Text(
                                text = "Resend code",
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            haptics.light()
                            showHelpSheet = true
                        },
                        enabled = isEntering,
                        modifier = Modifier.testTag("otp_help_button")
                    ) {
                        Text(
                            text = "Did not get the code?",
                            color = tokens.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showHelpSheet) {
        AuthOtpHelpSheet(
            formattedPhone = formattedPhone.ifBlank { submittedPhoneE164 },
            onDismiss = { showHelpSheet = false }
        )
    }
}

// ==========================================
// PREVIEWS FOR EVERY STEP IN DARK AND LIGHT
// ==========================================

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Hero - Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewAuthHeroDark() {
    PulseChatTheme(darkTheme = true) {
        AuthHeroScreen(
            onStartMessaging = {},
            onOpenTerms = {},
            onOpenPrivacy = {}
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Hero - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun PreviewAuthHeroLight() {
    PulseChatTheme(darkTheme = false) {
        AuthHeroScreen(
            onStartMessaging = {},
            onOpenTerms = {},
            onOpenPrivacy = {}
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Phone - Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewAuthPhoneDark() {
    PulseChatTheme(darkTheme = true) {
        AuthPhoneScreen(
            phoneInput = "9876543210",
            onPhoneInputChange = {},
            selectedCountry = CountryDialCode("IN", "India", "+91", 10, 10, "98765 43210", "^[6-9]"),
            onInternationalCountryDetected = { _, _ -> },
            onCountryClick = {},
            isPhoneValid = true,
            isLoading = false,
            errorMessage = null,
            onContinue = {},
            onBack = {}
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Phone - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun PreviewAuthPhoneLight() {
    PulseChatTheme(darkTheme = false) {
        AuthPhoneScreen(
            phoneInput = "9876543210",
            onPhoneInputChange = {},
            selectedCountry = CountryDialCode("IN", "India", "+91", 10, 10, "98765 43210", "^[6-9]"),
            onInternationalCountryDetected = { _, _ -> },
            onCountryClick = {},
            isPhoneValid = true,
            isLoading = false,
            errorMessage = null,
            onContinue = {},
            onBack = {}
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Code - Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewAuthCodeDark() {
    PulseChatTheme(darkTheme = true) {
        val controller = rememberTossOtpAnimationController()
        AuthCodeScreen(
            submittedPhoneE164 = "+919876543210",
            otpCode = "482",
            onOtpCodeChange = {},
            otpAnimationController = controller,
            resendSecondsRemaining = 30,
            isLoading = false,
            errorMessage = null,
            onBack = {},
            onWrongNumber = {},
            onResend = {}
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(name = "Code - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun PreviewAuthCodeLight() {
    PulseChatTheme(darkTheme = false) {
        val controller = rememberTossOtpAnimationController()
        AuthCodeScreen(
            submittedPhoneE164 = "+919876543210",
            otpCode = "482",
            onOtpCodeChange = {},
            otpAnimationController = controller,
            resendSecondsRemaining = 30,
            isLoading = false,
            errorMessage = null,
            onBack = {},
            onWrongNumber = {},
            onResend = {}
        )
    }
}
