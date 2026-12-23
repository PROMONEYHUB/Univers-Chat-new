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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.components.BubbleAmbientField
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PulseChatTheme
import com.example.ui.theme.TelegramDarkBackground
import com.example.ui.theme.TelegramDarkCardSurface
import com.example.ui.theme.UniversPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthStep {
    HERO,
    PHONE,
    CODE
}

private val HeroBackground = Color(0xFF0E0E0F)
private val HeroPrimaryText = Color(0xFFF4F1EC)
private val HeroSecondaryText = Color(0xFF9A958C)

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
 * 1. Hero Screen — Full-bleed dark background, no card, no border, no glow.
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

    // Keep system bar icons light while full-bleed dark Hero is shown
    if (!view.isInEditMode) {
        val originalIsDark = tokens.isDark
        DisposableEffect(view, originalIsDark) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !originalIsDark
                controller?.isAppearanceLightNavigationBars = !originalIsDark
            }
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
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
            nameAlphaProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            )
            buttonSlideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            )
            AuthLaunchState.heroIntroCompleted = true
        }
    }

    val legalText = remember(onOpenTerms, onOpenPrivacy) {
        val linkStyle = TextLinkStyles(
            style = SpanStyle(
                color = Color(0xFFFF5A36),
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
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF141312),
                        HeroBackground,
                        Color(0xFF0B0B0C)
                    )
                )
            )
    ) {
        val minHeight = maxHeight
        BubbleAmbientField(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper midnight-navy hero stage with glowing BrandMark orb
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 24.dp, end = 24.dp, bottom = 28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(188.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF5A36).copy(alpha = 0.24f),
                                        UniversPrimary.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    BrandMark(
                        size = 132.dp,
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

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        val p = nameAlphaProgress.value
                        alpha = p
                        translationY = (1f - p) * 12.dp.toPx()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 44.sp,
                            lineHeight = 48.sp
                        ),
                        color = HeroPrimaryText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Instant, private messaging.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = HeroSecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Curved swooping bottom action panel matching AppLockOverlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val w = size.width
                    val h = size.height
                    val sheetPath = Path().apply {
                        moveTo(0f, 44.dp.toPx())
                        cubicTo(
                            w * 0.28f, -10.dp.toPx(),
                            w * 0.68f, 76.dp.toPx(),
                            w, 16.dp.toPx()
                        )
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        path = sheetPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF171718),
                                Color(0xFF141415),
                                Color(0xFF0E0E0F)
                            )
                        )
                    )
                    val rimPath = Path().apply {
                        moveTo(0f, 44.dp.toPx())
                        cubicTo(
                            w * 0.28f, -10.dp.toPx(),
                            w * 0.68f, 76.dp.toPx(),
                            w, 16.dp.toPx()
                        )
                    }
                    drawPath(
                        path = rimPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFFF5A36).copy(alpha = 0.42f),
                                Color(0xFFF4F1EC).copy(alpha = 0.14f),
                                Color(0xFFFF5A36).copy(alpha = 0.20f)
                            )
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .navigationBarsPadding()
                        .padding(top = 74.dp, start = 24.dp, end = 24.dp, bottom = 28.dp)
                        .graphicsLayer {
                            val p = buttonSlideProgress.value
                            alpha = p
                            translationY = (1f - p) * 20.dp.toPx()
                        }
                ) {
                    Text(
                        text = "Conversations that feel alive",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = HeroPrimaryText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Fast chats, crisp voice & video calls, and private device lock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HeroSecondaryText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    AuthContinueButton(
                        text = "Start messaging",
                        onClick = onStartMessaging,
                        enabled = true,
                        isLoading = false,
                        forceDarkSurfaceContrast = true,
                        testTag = "hero_start_messaging_button"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = legalText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = HeroSecondaryText,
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

                Text(
                    text = "Your phone number",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "We will send a 6-digit code to your WhatsApp",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.textSecondary
                )

                Spacer(modifier = Modifier.height(28.dp))

                AuthCountryRow(
                    selectedCountry = selectedCountry,
                    onClick = onCountryClick,
                    enabled = !isLoading
                )

                Spacer(modifier = Modifier.height(12.dp))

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

                Text(
                    text = "Enter the code",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "We sent it to WhatsApp $formattedPhone",
                    style = MaterialTheme.typography.bodyLarge,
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
                        color = tokens.accentBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                UniversOtpBoxes(
                    code = otpCode,
                    onCodeChange = onOtpCodeChange,
                    controller = otpAnimationController,
                    isPhoneLoading = isLoading,
                    errorMessage = errorMessage
                )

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

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (resendSecondsRemaining > 0) {
                        Text(
                            text = "Resend code in ${formatCountdown(resendSecondsRemaining)}",
                            style = MaterialTheme.typography.bodyMedium,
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
                                color = tokens.accentBlue,
                                fontWeight = FontWeight.SemiBold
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
@Preview(name = "Hero - Dark", showBackground = true, backgroundColor = 0xFF0E0E0F)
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
@Preview(name = "Hero - Light", showBackground = true, backgroundColor = 0xFFFAF8F5)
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
@Preview(name = "Phone - Dark", showBackground = true, backgroundColor = 0xFF0E0E0F)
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
@Preview(name = "Phone - Light", showBackground = true, backgroundColor = 0xFFFAF8F5)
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
@Preview(name = "Code - Dark", showBackground = true, backgroundColor = 0xFF0E0E0F)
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
@Preview(name = "Code - Light", showBackground = true, backgroundColor = 0xFFFAF8F5)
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
