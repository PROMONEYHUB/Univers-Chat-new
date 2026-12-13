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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
 * Small frosted glass loading ring pill used across Auth & OTP verification.
 */
@Composable
fun GlassLoadingRing(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 22.dp,
    ringColor: Color = LocalGlassTokens.current.accentCyan,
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
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glass_ring_angle"
        )
        angle
    }

    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            style = Stroke(width = stroke)
        )
        drawArc(
            brush = Brush.sweepGradient(
                listOf(
                    Color.Transparent,
                    ringColor.copy(alpha = 0.45f),
                    Color.White
                )
            ),
            startAngle = rotation,
            sweepAngle = 220f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * Glass "Continue" pill button with luminous tint, specular rim, spring press & light haptic.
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
        targetValue = if (isPressed && enabled && !isLoading && !reduceMotion) 0.97f else 1f,
        animationSpec = Motion.SnappyFloat,
        label = "glass_btn_scale"
    )
    val buttonAlpha by animateFloatAsState(
        targetValue = if (!enabled) 0.45f else 1f,
        animationSpec = Motion.fastTween(),
        label = "glass_btn_alpha"
    )

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(ModernAuthTokens.FieldHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = buttonAlpha
            }
            .testTag(testTag),
        shape = CircleShape,
        blurRadius = 16.dp,
        tintColor = if (enabled) tokens.accentBlue else Color.White,
        tintAlpha = if (enabled) (if (tokens.isDark) 0.34f else 0.78f) else (if (tokens.isDark) 0.10f else 0.32f),
        highlighted = enabled || isPressed,
        highlightColor = if (enabled) tokens.accentCyan else null,
        borderWidth = if (enabled) 1.25.dp else 1.dp,
        shadowElevation = if (enabled) 12.dp else 4.dp,
        enableBlur = false,
        contentAlignment = Alignment.Center,
        onClick = if (enabled && !isLoading) {
            {
                haptics.light()
                onClick()
            }
        } else null,
        enabled = enabled && !isLoading
    ) {
        if (isLoading) {
            GlassLoadingRing(size = 22.dp, ringColor = tokens.accentCyan)
        } else {
            Text(
                text = text,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.25.sp
            )
        }
    }
}

/**
 * Liquid Glass Pill Text Input Field with glowing focus border.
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

    val focusHaloAlpha by animateFloatAsState(
        targetValue = if (isFocused) 0.42f else 0f,
        animationSpec = Motion.fastTween(),
        label = "input_glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (focusHaloAlpha > 0.01f) {
                    val corner = size.height / 2f
                    drawRoundRect(
                        color = tokens.accentCyan.copy(alpha = focusHaloAlpha * 0.45f),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = 5.dp.toPx())
                    )
                }
            }
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(ModernAuthTokens.FieldHeight),
            shape = CircleShape,
            blurRadius = 16.dp,
            highlighted = isFocused,
            highlightColor = tokens.accentCyan,
            borderWidth = if (isFocused) 1.5.dp else 1.dp,
            shadowElevation = if (isFocused) 10.dp else 4.dp,
            enableBlur = false,
            contentPadding = PaddingValues(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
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
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(tokens.accentCyan),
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
                                color = tokens.textSecondary,
                                fontSize = 16.sp
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }
    }
}

/**
 * Glass Pill Phone Input Field with Country Chip and glowing cyan-blue focus border.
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

    val focusHaloAlpha by animateFloatAsState(
        targetValue = if (isFocused) 0.45f else 0f,
        animationSpec = Motion.fastTween(),
        label = "phone_glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (focusHaloAlpha > 0.01f) {
                    val corner = size.height / 2f
                    drawRoundRect(
                        color = tokens.accentCyan.copy(alpha = focusHaloAlpha * 0.45f),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = 5.dp.toPx())
                    )
                }
            }
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(ModernAuthTokens.FieldHeight),
            shape = CircleShape,
            blurRadius = 16.dp,
            highlighted = isFocused,
            highlightColor = tokens.accentCyan,
            borderWidth = if (isFocused) 1.5.dp else 1.dp,
            shadowElevation = if (isFocused) 10.dp else 4.dp,
            enableBlur = false,
            contentPadding = PaddingValues(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (tokens.isDark) 0.08f else 0.35f))
                        .clickable(enabled = enabled) {
                            haptics.light()
                            onCountryClick()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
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
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select country",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(Color.White.copy(alpha = if (tokens.isDark) 0.18f else 0.35f))
                )
                Spacer(modifier = Modifier.width(12.dp))

                BasicTextField(
                    value = phoneInput,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == ' ' }.take(16)
                        onPhoneInputChange(filtered)
                    },
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = tokens.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    ),
                    cursorBrush = SolidColor(tokens.accentCyan),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag(testTag),
                    decorationBox = { innerTextField ->
                        if (phoneInput.isEmpty()) {
                            Text(
                                text = "98765 43210",
                                color = tokens.textSecondary.copy(alpha = 0.72f),
                                fontSize = 16.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }
    }
}

/**
 * Logo Header with gentle floating bob animation over luminous liquid glass halo.
 */
@Composable
fun UniversLogoHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current

    val floatOffsetDp = if (reduceMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "logo_float")
        val y by infinite.animateFloat(
            initialValue = -4.5f,
            targetValue = 4.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_float_y"
        )
        y
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                GlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("auth_back_button"),
                    blurRadius = 14.dp,
                    shadowElevation = 4.dp,
                    enableBlur = false,
                    pressScale = 0.94f,
                    contentAlignment = Alignment.Center,
                    onClick = onBack
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Gently floating logo badge with luminous radial glow
        Box(
            modifier = Modifier
                .size(86.dp)
                .graphicsLayer {
                    translationY = floatOffsetDp.dp.toPx()
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
            GlassSurface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                highlighted = true,
                highlightColor = tokens.accentCyan,
                shadowElevation = 10.dp,
                enableBlur = false,
                contentAlignment = Alignment.Center
            ) {
                UniversLogoMark(size = 46.dp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            lineHeight = 33.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subtitle,
            fontSize = 14.5.sp,
            color = tokens.textSecondary,
            lineHeight = 21.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * Six Liquid Glass OTP boxes:
 * - Active box glows and pulses
 * - Each typed digit pops in with a spring scale
 * - When all six are entered / verifying, boxes ripple in a left-to-right wave
 * - Wrong code shakes horizontally with haptic buzz and soft red glow, then clears
 * - Success turns boxes green one after the other left-to-right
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

    // Active box smooth pulse transition
    val pulseFraction = if (reduceMotion) {
        0.8f
    } else {
        val infinite = rememberInfiniteTransition(label = "otp_active_pulse")
        val p by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "otp_pulse_alpha"
        )
        p
    }

    // Blinking cursor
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

    // Per-box pop scale + left-to-right ripple vertical wave offset
    val boxScales = remember { List(6) { Animatable(1f) } }
    val boxWaveY = remember { List(6) { Animatable(0f) } }

    // Pop animation + light haptic when a digit is entered
    var lastCodeLength by remember { mutableIntStateOf(code.length) }
    LaunchedEffect(code) {
        if (code.length > lastCodeLength && code.isNotEmpty()) {
            haptics.light()
            val idx = (code.length - 1).coerceIn(0, 5)
            if (!reduceMotion) {
                boxScales[idx].animateTo(
                    targetValue = 1.15f,
                    animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
                )
                boxScales[idx].animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                )
            }
        }
        lastCodeLength = code.length
    }

    // Haptic buzz when wrong-code error flash starts
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            haptics.error()
        }
    }

    // Sequential left-to-right wave ripple when all 6 digits are entered & verifying
    val isVerifyingRipple = (controller.state == OtpVerificationState.Verifying || isPhoneLoading) && code.length == 6
    LaunchedEffect(isVerifyingRipple, reduceMotion) {
        if (isVerifyingRipple && !reduceMotion) {
            while (true) {
                for (i in 0 until 6) {
                    launch {
                        boxWaveY[i].animateTo(-6f, tween(160, easing = FastOutSlowInEasing))
                        boxWaveY[i].animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        boxScales[i].animateTo(1.07f, tween(140, easing = FastOutSlowInEasing))
                        boxScales[i].animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
                    }
                    delay(75L)
                }
                delay(240L)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    repeat(6) { index ->
                        val char = code.getOrNull(index)?.toString().orEmpty()
                        val isCurrentActive = index == code.length.coerceAtMost(5) &&
                            code.length < 6 &&
                            controller.state == OtpVerificationState.Entering
                        val isFilled = char.isNotEmpty()
                        val successProgress = controller.boxSuccessProgress[index].value
                        val errorProgress = controller.errorFlash.value
                        val successScaleBoost = 1f + (0.06f * kotlin.math.sin(successProgress * Math.PI).toFloat())

                        val semanticColor = when {
                            successProgress > 0.05f -> lerp(tokens.accentCyan, tokens.successGreen, successProgress)
                            errorProgress > 0.05f -> tokens.errorRed
                            isCurrentActive || isFilled -> tokens.accentCyan
                            else -> null
                        }

                        val boxTintAlpha = when {
                            successProgress > 0.05f -> 0.24f * successProgress + 0.10f
                            errorProgress > 0.05f -> 0.22f * errorProgress + 0.10f
                            isCurrentActive -> 0.14f
                            isFilled -> 0.12f
                            else -> null
                        }

                        val glowBorderWidth by animateDpAsState(
                            targetValue = when {
                                successProgress > 0.1f -> 1.7.dp
                                errorProgress > 0.1f -> 1.7.dp
                                isCurrentActive -> (1.3f + 0.5f * pulseFraction).dp
                                isFilled -> 1.25.dp
                                else -> 1.dp
                            },
                            animationSpec = Motion.fastTween(),
                            label = "otp_border_w_$index"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .graphicsLayer {
                                    val s = boxScales[index].value * successScaleBoost
                                    scaleX = s
                                    scaleY = s
                                    translationY = boxWaveY[index].value.dp.toPx()
                                }
                                .drawBehind {
                                    // Soft glow aura for active pulse, wrong-code red glow, or success green glow
                                    val corner = 18.dp.toPx()
                                    when {
                                        successProgress > 0.05f -> {
                                            drawRoundRect(
                                                color = tokens.successGreen.copy(alpha = 0.42f * successProgress),
                                                cornerRadius = CornerRadius(corner, corner),
                                                style = Stroke(width = 5.dp.toPx())
                                            )
                                        }
                                        errorProgress > 0.05f -> {
                                            drawRoundRect(
                                                color = tokens.errorRed.copy(alpha = 0.48f * errorProgress),
                                                cornerRadius = CornerRadius(corner, corner),
                                                style = Stroke(width = 6.dp.toPx())
                                            )
                                        }
                                        isCurrentActive -> {
                                            drawRoundRect(
                                                color = tokens.accentCyan.copy(alpha = 0.34f * pulseFraction),
                                                cornerRadius = CornerRadius(corner, corner),
                                                style = Stroke(width = 5.dp.toPx())
                                            )
                                        }
                                    }
                                }
                        ) {
                            GlassSurface(
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(18.dp),
                                blurRadius = 16.dp,
                                tintColor = if (successProgress > 0.1f) {
                                    tokens.successGreen
                                } else if (errorProgress > 0.1f) {
                                    tokens.errorRed
                                } else {
                                    null
                                },
                                tintAlpha = boxTintAlpha,
                                highlighted = isCurrentActive || isFilled || successProgress > 0.1f || errorProgress > 0.1f,
                                highlightColor = semanticColor,
                                borderWidth = glowBorderWidth,
                                shadowElevation = if (isCurrentActive) 8.dp else 4.dp,
                                enableBlur = false,
                                contentAlignment = Alignment.Center
                            ) {
                                if (char.isNotEmpty()) {
                                    Text(
                                        text = char,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (successProgress > 0.5f) Color.White else tokens.textPrimary
                                    )
                                } else if (isCurrentActive) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.2.dp)
                                            .height(22.dp)
                                            .clip(CircleShape)
                                            .background(tokens.accentCyan.copy(alpha = cursorAlpha))
                                    )
                                }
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
                    items(filteredCountries.size) { index ->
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
