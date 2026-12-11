package com.example.ui.auth

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.ui.components.UniversLogoMark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Modern Design System Tokens for Univers Chat Authentication.
 */
object ModernAuthTokens {
    val Background = Color(0xFF0B0F17)
    val Surface = Color(0xFF141A26)
    val ElevatedSurface = Color(0xFF1B2333)
    val Border = Color(0xFF263045)
    val BorderFocused = Color(0xFF2F7BFF)

    val PrimaryBlue = Color(0xFF2F7BFF)
    val PrimaryBlueEnd = Color(0xFF5B8CFF)

    val TextPrimary = Color(0xFFF3F6FB)
    val TextSecondary = Color(0xFF8B96A8)

    val Error = Color(0xFFFF5C6C)
    val Success = Color(0xFF22C55E)

    val PrimaryGradient = Brush.horizontalGradient(
        listOf(PrimaryBlue, PrimaryBlueEnd)
    )

    val FieldCornerRadius = 16.dp
    val FieldHeight = 56.dp
    val HorizontalPadding = 24.dp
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
 * Modern Full-Width Primary Action Button (56dp tall, blue gradient,
 * disabled state at 40% blue opacity - never grey on black, 0.97 press scale).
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
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val reduceMotion = com.example.ui.components.LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading && !reduceMotion) 0.96f else 1f,
        animationSpec = com.example.ui.components.Motion.SnappyFloat,
        label = "btn_press_scale"
    )

    val buttonAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = when {
            !enabled -> 0.40f
            isPressed && !isLoading -> 0.92f
            else -> 1f
        },
        animationSpec = com.example.ui.components.Motion.SnappyFloat,
        label = "btn_press_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ModernAuthTokens.FieldHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = buttonAlpha
            }
            .clip(RoundedCornerShape(ModernAuthTokens.FieldCornerRadius))
            .background(ModernAuthTokens.PrimaryGradient)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.light()
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.4.dp
            )
        } else {
            Text(
                text = text,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp
            )
        }
    }
}

/**
 * Modern Outlined Text Input Field (56dp, 16dp rounded corner,
 * #263045 border that turns #2F7BFF with soft glow on focus).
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
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) ModernAuthTokens.BorderFocused else ModernAuthTokens.Border,
        animationSpec = tween(180),
        label = "input_border_color"
    )

    val borderWidth = if (isFocused) 1.6.dp else 1.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ModernAuthTokens.FieldHeight)
            .clip(RoundedCornerShape(ModernAuthTokens.FieldCornerRadius))
            .background(ModernAuthTokens.Surface)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(ModernAuthTokens.FieldCornerRadius)
            )
            .padding(horizontal = 16.dp),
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
                    color = ModernAuthTokens.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(ModernAuthTokens.PrimaryBlue),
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
                            color = ModernAuthTokens.TextSecondary,
                            fontSize = 16.sp
                        )
                    }
                    innerTextField()
                }
            )
        }
    }
}

/**
 * Modern Phone Input Field with Country Chip (flag + dial code) defaulting
 * from the device locale, with search dialog.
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
    var isFocused by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) ModernAuthTokens.BorderFocused else ModernAuthTokens.Border,
        animationSpec = tween(180),
        label = "phone_border_color"
    )
    val borderWidth = if (isFocused) 1.6.dp else 1.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ModernAuthTokens.FieldHeight)
            .clip(RoundedCornerShape(ModernAuthTokens.FieldCornerRadius))
            .background(ModernAuthTokens.Surface)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(ModernAuthTokens.FieldCornerRadius)
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Country Chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCountryClick()
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("country_picker_chip")
            ) {
                Text(
                    text = selectedCountry.flag,
                    fontSize = 20.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = selectedCountry.dialCode,
                    color = ModernAuthTokens.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Select country",
                    tint = ModernAuthTokens.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Divider
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(ModernAuthTokens.Border)
            )
            Spacer(modifier = Modifier.width(12.dp))

            // Phone Number Input
            BasicTextField(
                value = phoneInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == ' ' }.take(16)
                    onPhoneInputChange(filtered)
                },
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    color = ModernAuthTokens.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                cursorBrush = SolidColor(ModernAuthTokens.PrimaryBlue),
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
                            color = ModernAuthTokens.TextSecondary.copy(alpha = 0.7f),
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

/**
 * Logo Header with soft radial blue glow instead of faint topographic wave lines.
 */
@Composable
fun UniversLogoHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("auth_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ModernAuthTokens.TextPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Logo with soft blue glow
        Box(
            modifier = Modifier.size(80.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ModernAuthTokens.PrimaryBlue.copy(alpha = 0.30f),
                                ModernAuthTokens.PrimaryBlue.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
            UniversLogoMark(size = 44.dp)
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Title 30sp Semibold
        Text(
            text = title,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = ModernAuthTokens.TextPrimary,
            lineHeight = 36.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Subtitle 15sp secondary text
        Text(
            text = subtitle,
            fontSize = 15.sp,
            color = ModernAuthTokens.TextSecondary,
            lineHeight = 22.sp
        )
    }
}

/**
 * Six 48x56dp OTP digit boxes with popping spring scale, blue border glow,
 * blinking cursor, 3x horizontal shake, reserved error space, resend countdown,
 * and Toss success animation integration.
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
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(controller.state) {
        if (controller.state != OtpVerificationState.Entering) {
            keyboardController?.hide()
        }
    }

    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val boxCenters = remember { FloatArray(6) { 0f } }

    // Blinking cursor transition
    val infiniteTransition = rememberInfiniteTransition(label = "cursor_blink")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )

    // Per-box pop scale
    val boxScales = remember { List(6) { Animatable(1f) } }

    // Track digit additions to trigger pop
    var lastCodeLength by remember { mutableIntStateOf(code.length) }
    LaunchedEffect(code) {
        if (code.length > lastCodeLength && code.isNotEmpty()) {
            val idx = (code.length - 1).coerceIn(0, 5)
            boxScales[idx].animateTo(
                targetValue = 1.12f,
                animationSpec = spring(
                    dampingRatio = 0.50f,
                    stiffness = Spring.StiffnessMedium
                )
            )
            boxScales[idx].animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        lastCodeLength = code.length
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = controller.shakeOffset.value.dp.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        // Hidden BasicTextField capturing all 6 digits and clipboard paste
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
                // 6 Boxes of 48x56dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            rowWidthPx = coords.size.width.toFloat()
                            rowHeightPx = coords.size.height.toFloat()
                        },
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    repeat(6) { index ->
                        val char = code.getOrNull(index)?.toString().orEmpty()
                        val isCurrentActive = index == code.length.coerceAtMost(5) && code.length < 6 && controller.state == OtpVerificationState.Entering
                        val isFilled = char.isNotEmpty()

                        val baseBorder = when {
                            isCurrentActive -> ModernAuthTokens.BorderFocused
                            isFilled -> ModernAuthTokens.PrimaryBlue.copy(alpha = 0.60f)
                            else -> ModernAuthTokens.Border
                        }

                        // Blend with error flash during wrong code shake
                        val animatedBorder = androidx.compose.ui.graphics.lerp(
                            baseBorder,
                            ModernAuthTokens.Error,
                            controller.errorFlash.value
                        ).copy(alpha = (if (isFilled || isCurrentActive) 1f else 0.70f) * controller.boxBorderBgAlpha.value)

                        val baseContainer = if (isFilled) {
                            ModernAuthTokens.PrimaryBlue.copy(alpha = 0.12f)
                        } else {
                            ModernAuthTokens.Surface
                        }
                        val animatedContainer = androidx.compose.ui.graphics.lerp(
                            baseContainer,
                            ModernAuthTokens.Error.copy(alpha = 0.20f),
                            controller.errorFlash.value
                        ).copy(alpha = controller.boxBorderBgAlpha.value)

                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(56.dp)
                                .graphicsLayer {
                                    scaleX = boxScales[index].value
                                    scaleY = boxScales[index].value
                                }
                                .onGloballyPositioned { boxCoords ->
                                    val pos = boxCoords.positionInParent()
                                    boxCenters[index] = pos.x + (boxCoords.size.width / 2f)
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(animatedContainer)
                                .border(
                                    width = if (isCurrentActive) 1.8.dp else 1.2.dp,
                                    color = animatedBorder,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val containerCenterX = rowWidthPx / 2f
                            val charSpacingPx = 18.dp.value * (rowWidthPx / 360f).coerceIn(0.85f, 1.4f)
                            val targetCenterX = containerCenterX + (index - 2.5f) * charSpacingPx
                            val deltaX = targetCenterX - boxCenters[index]

                            if (char.isNotEmpty()) {
                                Text(
                                    text = char,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ModernAuthTokens.TextPrimary,
                                    modifier = Modifier.graphicsLayer {
                                        translationX = deltaX * controller.digitMergeProgress.value
                                        val currentScale = controller.digitScale.value * (1f - controller.digitDissolve.value).coerceAtLeast(0f)
                                        scaleX = currentScale
                                        scaleY = currentScale
                                        alpha = (1f - controller.digitDissolve.value).coerceIn(0f, 1f)
                                    }
                                )
                            } else if (isCurrentActive) {
                                // Blinking cursor
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(20.dp)
                                        .background(ModernAuthTokens.PrimaryBlue.copy(alpha = cursorAlpha))
                                )
                            }
                        }
                    }
                }
            }
        )

        // Overlay: Brand circle bloom & white checkmark PathMeasure (Phases 4-6)
        if (controller.circleScale.value > 0f) {
            val circleDiameter = 72.dp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(circleDiameter)
                        .graphicsLayer {
                            scaleX = controller.circleScale.value
                            scaleY = controller.circleScale.value
                        }
                ) {
                    Canvas(modifier = Modifier.size(circleDiameter)) {
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val radius = size.minDimension / 2f

                        // Brand circle
                        drawCircle(
                            color = ModernAuthTokens.PrimaryBlue,
                            radius = radius
                        )

                        // White checkmark drawn with PathMeasure trimming from 0 to 1
                        val checkProgress = controller.checkmarkProgress.value
                        if (checkProgress > 0f) {
                            val fullPath = Path().apply {
                                moveTo(centerX - 0.32f * radius, centerY + 0.02f * radius)
                                lineTo(centerX - 0.08f * radius, centerY + 0.28f * radius)
                                lineTo(centerX + 0.36f * radius, centerY - 0.22f * radius)
                            }
                            val measure = PathMeasure()
                            measure.setPath(fullPath, forceClosed = false)
                            val totalLen = measure.length
                            if (totalLen > 0f) {
                                val trimmed = Path()
                                measure.getSegment(
                                    startDistance = 0f,
                                    stopDistance = totalLen * checkProgress.coerceIn(0f, 1f),
                                    destination = trimmed,
                                    startWithMoveTo = true
                                )
                                drawPath(
                                    path = trimmed,
                                    color = Color.White,
                                    style = Stroke(
                                        width = 4.5.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // "Verified" label fades in & glides up 16dp
                Text(
                    text = "Verified",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = ModernAuthTokens.TextPrimary,
                    modifier = Modifier.graphicsLayer {
                        alpha = controller.successLabelAlpha.value
                        translationY = controller.successLabelOffsetY.value.dp.toPx()
                    }
                )
            }
        }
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
 * Clean Dark Theme Country Picker Dialog with search, flag, and dial code.
 */
@Composable
fun ModernCountryPickerDialog(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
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
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ModernAuthTokens.ElevatedSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ModernAuthTokens.Border, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Country",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ModernAuthTokens.TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = ModernAuthTokens.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(48) },
                    placeholder = {
                        Text(
                            "Search country or +code",
                            color = ModernAuthTokens.TextSecondary,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ModernAuthTokens.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ModernAuthTokens.Surface,
                        unfocusedContainerColor = ModernAuthTokens.Surface,
                        focusedBorderColor = ModernAuthTokens.BorderFocused,
                        unfocusedBorderColor = ModernAuthTokens.Border,
                        focusedTextColor = ModernAuthTokens.TextPrimary,
                        unfocusedTextColor = ModernAuthTokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                androidx.compose.foundation.lazy.LazyColumn(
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) ModernAuthTokens.PrimaryBlue.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelect(country)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(text = country.flag, fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = country.name,
                                color = ModernAuthTokens.TextPrimary,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = country.dialCode,
                                color = if (isSelected) ModernAuthTokens.PrimaryBlue else ModernAuthTokens.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
