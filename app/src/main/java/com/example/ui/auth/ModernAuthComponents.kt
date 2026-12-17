package com.example.ui.auth

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.components.GlassSurface
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.UniversLogoMark
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Pure Liquid Glass Design Tokens alias for Auth components.
 */
object ModernAuthTokens {
    val Background = Color(0xFF000000)
    val Surface = Color(0x1CFFFFFF)
    val ElevatedSurface = Color(0x24FFFFFF)
    val Border = Color(0x3DFFFFFF)
    val BorderFocused = Color(0xFFE4E4E7)

    val PrimaryBlue = Color(0xFF2563EB)
    val PrimaryBlueEnd = Color(0xFF1D4ED8)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xA6FFFFFF)

    val Error = Color(0xFFFF453A)
    val Success = Color(0xFF22C55E)

    val PrimaryGradient = Brush.horizontalGradient(
        listOf(PrimaryBlue, PrimaryBlueEnd)
    )

    val FieldCornerRadius = 28.dp
    val FieldHeight = 56.dp
    val HorizontalPadding = 20.dp
}

/**
 * Checks if system reduced animations setting is active.
 */
fun isSystemReducedMotion(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

/**
 * Clean circular loading indicator used across Auth & OTP verification.
 */
@Composable
fun GlassLoadingRing(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 22.dp,
    ringColor: Color = LocalGlassTokens.current.accentBlue,
    strokeWidth: androidx.compose.ui.unit.Dp = 2.4.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val rotation = if (reduceMotion) {
        45f
    } else {
        val infinite = rememberInfiniteTransition(label = "glass_loading_ring")
        val angle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glass_ring_angle"
        )
        angle
    }

    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        drawCircle(
            color = ringColor.copy(alpha = 0.22f),
            style = Stroke(width = stroke)
        )
        drawArc(
            color = ringColor,
            startAngle = rotation,
            sweepAngle = 210f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * Crisp primary action button with solid brand fill, subtle press scale, and clean contrast.
 */
@Composable
fun UniversPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    testTag: String = "primary_button"
) {
    val haptics = rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading && !reduceMotion) 0.98f else 1f,
        animationSpec = Motion.SnappyFloat,
        label = "glass_btn_scale"
    )
    val buttonAlpha by animateFloatAsState(
        targetValue = if (!enabled) 0.42f else 1f,
        animationSpec = Motion.fastTween(),
        label = "glass_btn_alpha"
    )

    val bgColor = if (enabled || isLoading) {
        tokens.accentBlue
    } else if (tokens.isDark) {
        Color(0xFF1E2636)
    } else {
        Color(0xFFCBD5E1)
    }
    val labelColor = if (enabled || isLoading) Color.White else tokens.textSecondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = buttonAlpha
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                onClick = {
                    haptics.light()
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            GlassLoadingRing(size = 20.dp, ringColor = Color.White, strokeWidth = 2.2.dp)
        } else {
            Text(
                text = text,
                color = labelColor,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            )
        }
    }
}

/**
 * Clean tonal text input field with crisp focus ring.
 */
@Composable
fun UniversInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    testTag: String = "input_field"
) {
    val tokens = LocalGlassTokens.current
    var isFocused by remember { mutableStateOf(false) }

    val fieldShape = RoundedCornerShape(16.dp)
    val fieldBg = if (tokens.isDark) {
        if (isFocused) Color(0xFF1A202D) else Color(0xFF151A24)
    } else {
        if (isFocused) Color.White else Color(0xFFF8FAFC)
    }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) tokens.accentBlue else tokens.borderMid,
        animationSpec = Motion.fastTween(),
        label = "input_border_color"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(fieldShape)
            .background(fieldBg)
            .border(
                width = if (isFocused) 1.5.dp else 0.9.dp,
                color = borderColor,
                shape = fieldShape
            )
            .padding(horizontal = 16.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(12.dp))
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            textStyle = TextStyle(
                color = tokens.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(tokens.accentBlue),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { isFocused = it.isFocused }
                .testTag(testTag),
            decorationBox = { innerTextField ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = tokens.textSecondary.copy(alpha = 0.78f),
                        fontSize = 15.5.sp
                    )
                }
                innerTextField()
            }
        )
    }
}

/**
 * Clean Phone Input Field with Country Chip and crisp focus border.
 */
@Composable
fun UniversPhoneField(
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    selectedCountry: CountryDialCode,
    onCountryClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "phone_input"
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    var isFocused by remember { mutableStateOf(false) }

    val fieldShape = RoundedCornerShape(16.dp)
    val fieldBg = if (tokens.isDark) {
        if (isFocused) Color(0xFF1B2333) else Color(0xFF141A26)
    } else {
        Color.White
    }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) tokens.accentBlue else tokens.borderMid,
        animationSpec = Motion.fastTween(),
        label = "phone_border_color"
    )
    val maxDigitsCap = (selectedCountry.maxDigits + 4).coerceAtLeast(10)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(fieldShape)
            .background(fieldBg)
            .border(
                width = if (isFocused) 1.5.dp else 0.9.dp,
                color = borderColor,
                shape = fieldShape
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 54.dp)
                .clickable(enabled = enabled) {
                    haptics.light()
                    onCountryClick()
                }
                .padding(start = 14.dp, end = 10.dp)
                .testTag("country_picker_chip")
        ) {
            Text(
                text = selectedCountry.flag,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = selectedCountry.dialCode,
                color = tokens.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Select country",
                tint = tokens.textSecondary,
                modifier = Modifier.size(17.dp)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(26.dp)
                .background(tokens.borderMid)
        )

        BasicTextField(
            value = phoneInput,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() || it == ' ' }.take(maxDigitsCap)
                onPhoneInputChange(filtered)
            },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = tokens.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp
            ),
            cursorBrush = SolidColor(tokens.accentBlue),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .testTag(testTag),
            decorationBox = { innerTextField ->
                if (phoneInput.isEmpty()) {
                    Text(
                        text = selectedCountry.sampleNumber,
                        color = tokens.textSecondary.copy(alpha = 0.58f),
                        fontSize = 16.sp,
                        letterSpacing = 0.3.sp
                    )
                }
                innerTextField()
            }
        )
    }
}

/**
 * Clean centered brand header lockup with optional back button.
 */
@Composable
fun UniversLogoHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (tokens.isDark) Color(0xFF1A202C) else Color(0xFFEDF1F7)
                        )
                        .testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.16f else 0.10f))
                .border(
                    width = 0.9.dp,
                    color = tokens.accentBlue.copy(alpha = 0.28f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            UniversLogoMark(size = 48.dp)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = tokens.textPrimary,
            lineHeight = 31.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = tokens.textSecondary,
            lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * Six symmetric OTP digit cells with crisp active focus border, digit pop,
 * clean verifying wave, error shake, and sequential green success reveal.
 */
@Composable
fun UniversOtpBoxes(
    code: String,
    onCodeChange: (String) -> Unit,
    controller: TossOtpAnimationController,
    isPhoneLoading: Boolean,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reduceMotion = LocalReduceMotion.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(controller.state) {
        if (controller.state != OtpVerificationState.Entering) {
            keyboardController?.hide()
        }
    }

    val cursorAlpha = if (reduceMotion) {
        0.9f
    } else {
        val infinite = rememberInfiniteTransition(label = "otp_cursor_blink")
        val c by infinite.animateFloat(
            initialValue = 0.15f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(520, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "otp_cursor_alpha"
        )
        c
    }

    val boxScales = remember { List(6) { Animatable(1f) } }
    val boxWaveY = remember { List(6) { Animatable(0f) } }
    val animationScope = rememberCoroutineScope()

    var lastCodeLength by remember { mutableIntStateOf(code.length) }
    LaunchedEffect(code) {
        if (code.length > lastCodeLength && code.isNotEmpty()) {
            haptics.light()
            val idx = (code.length - 1).coerceIn(0, 5)
            if (!reduceMotion) {
                animationScope.launch {
                    boxScales[idx].stop()
                    boxScales[idx].animateTo(
                        targetValue = 1.08f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                    )
                    boxScales[idx].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
        } else if (code.isEmpty()) {
            boxScales.forEach { it.snapTo(1f) }
            boxWaveY.forEach { it.snapTo(0f) }
        }
        lastCodeLength = code.length
    }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            haptics.error()
        }
    }

    val isVerifyingRipple = (controller.state == OtpVerificationState.Verifying || isPhoneLoading) && code.length == 6
    LaunchedEffect(isVerifyingRipple, reduceMotion) {
        if (isVerifyingRipple && !reduceMotion) {
            try {
                while (true) {
                    for (i in 0 until 6) {
                        launch {
                            boxWaveY[i].animateTo(-4f, tween(150, easing = FastOutSlowInEasing))
                            boxWaveY[i].animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                        }
                        delay(70L)
                    }
                    delay(220L)
                }
            } finally {
                withContext(NonCancellable) {
                    boxWaveY.forEach { it.snapTo(0f) }
                }
            }
        } else {
            boxWaveY.forEach { it.snapTo(0f) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = controller.shakeOffset.value.dp.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = code,
            onValueChange = { raw ->
                if (controller.state == OtpVerificationState.Entering && !isPhoneLoading) {
                    val digits = raw.filter { it.isDigit() }.take(6)
                    if (digits != code) {
                        onCodeChange(digits)
                    }
                }
            },
            enabled = controller.state == OtpVerificationState.Entering && !isPhoneLoading,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(controller.focusRequester)
                .testTag("otp_code_hidden_input"),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val cellShape = RoundedCornerShape(14.dp)
                    repeat(6) { index ->
                        val char = code.getOrNull(index)?.toString().orEmpty()
                        val isCurrentActive = index == code.length.coerceAtMost(5) &&
                            code.length < 6 &&
                            controller.state == OtpVerificationState.Entering
                        val isFilled = char.isNotEmpty()
                        val successProgress = controller.boxSuccessProgress[index].value
                        val errorProgress = controller.errorFlash.value

                        val cellBg = when {
                            successProgress > 0.05f -> lerp(
                                if (tokens.isDark) Color(0xFF151A24) else Color(0xFFF8FAFC),
                                tokens.successGreen.copy(alpha = 0.22f),
                                successProgress
                            )
                            errorProgress > 0.05f -> lerp(
                                if (tokens.isDark) Color(0xFF151A24) else Color(0xFFF8FAFC),
                                tokens.errorRed.copy(alpha = 0.16f),
                                errorProgress
                            )
                            isCurrentActive -> if (tokens.isDark) Color(0xFF1B2232) else Color.White
                            isFilled -> if (tokens.isDark) Color(0xFF181F2C) else Color.White
                            else -> if (tokens.isDark) Color(0xFF141822) else Color(0xFFF4F6FA)
                        }

                        val cellBorderColor = when {
                            successProgress > 0.05f -> tokens.successGreen
                            errorProgress > 0.05f -> tokens.errorRed
                            isCurrentActive -> tokens.accentBlue
                            isFilled -> if (tokens.isDark) Color.White.copy(alpha = 0.26f) else Color(0xFF94A3B8)
                            else -> tokens.borderMid
                        }

                        val cellBorderWidth = if (isCurrentActive || successProgress > 0.1f || errorProgress > 0.1f) {
                            1.75.dp
                        } else if (isFilled) {
                            1.15.dp
                        } else {
                            0.9.dp
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .graphicsLayer {
                                    val s = boxScales[index].value
                                    scaleX = s
                                    scaleY = s
                                    translationY = boxWaveY[index].value.dp.toPx()
                                }
                                .clip(cellShape)
                                .background(cellBg)
                                .border(
                                    width = cellBorderWidth,
                                    color = cellBorderColor,
                                    shape = cellShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (char.isNotEmpty()) {
                                Text(
                                    text = char,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            } else if (isCurrentActive) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(tokens.accentBlue.copy(alpha = cursorAlpha))
                                )
                            }
                        }
                    }
                }
            }
        )
    }
}

/**
 * Formats seconds into mm:ss (e.g. 39 -> "0:39").
 */
fun formatCountdown(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}

/**
 * Floating Liquid Glass Country Picker Dialog with search, flag, and dial code.
 */
@Composable
fun ModernCountryPickerDialog(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredCountries = remember(searchQuery, selectedCountry) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val matches = if (q.isBlank()) {
            AllCountryCodes
        } else {
            val digitsQuery = q.filter { it.isDigit() }
            AllCountryCodes.filter { country ->
                country.name.lowercase(Locale.US).contains(q) ||
                    country.iso.lowercase(Locale.US) == q ||
                    country.dialCode.lowercase(Locale.US).contains(q) ||
                    (digitsQuery.isNotEmpty() && country.dialCode.drop(1).startsWith(digitsQuery))
            }
        }
        if (q.isBlank()) {
            listOf(selectedCountry) + matches.filter { it.iso != selectedCountry.iso }
        } else {
            matches
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassSurface(
            shape = RoundedCornerShape(28.dp),
            blurRadius = 22.dp,
            tintAlpha = if (tokens.isDark) 0.14f else 0.72f,
            shadowElevation = 20.dp,
            enableBlur = false,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (tokens.isDark) Color(0xF00A0A0C) else Color(0xEBFFFFFF),
                    RoundedCornerShape(28.dp)
                ),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Country",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = tokens.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                UniversInputField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(48) },
                    placeholder = "Search country or +code",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                ) {
                    items(
                        count = filteredCountries.size,
                        key = { index -> filteredCountries[index].iso },
                        contentType = { "country_row" }
                    ) { index ->
                        val country = filteredCountries[index]
                        val isSelected = country.iso == selectedCountry.iso

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) tokens.accentBlue.copy(alpha = 0.20f) else Color.Transparent
                                )
                                .clickable {
                                    haptics.light()
                                    onSelect(country)
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            Text(text = country.flag, fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = country.name,
                                color = tokens.textPrimary,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = country.dialCode,
                                color = if (isSelected) tokens.accentCyan else tokens.textSecondary,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = tokens.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
