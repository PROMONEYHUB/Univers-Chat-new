package com.example.ui.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Full-width 56dp flat accent button.
 * - Disabled state uses accent color at 38% opacity with a readable label.
 * - Loading state smoothly shrinks the button into a centered spinner.
 */
@Composable
fun AuthContinueButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    forceDarkSurfaceContrast: Boolean = false,
    testTag: String = "auth_continue_button"
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reduceMotion = LocalReduceMotion.current
    val isDark = forceDarkSurfaceContrast || tokens.isDark
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        enabled || isLoading -> tokens.accentBlue
        else -> tokens.accentBlue.copy(alpha = 0.28f)
    }
    val contentColor = when {
        enabled || isLoading -> tokens.onAccent
        else -> tokens.textSecondary
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val targetWidth = if (isLoading) 56.dp else maxWidth
        val animatedWidth by animateDpAsState(
            targetValue = targetWidth,
            animationSpec = if (reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
            label = "auth_btn_width"
        )
        val cornerRadius by animateDpAsState(
            targetValue = if (isLoading) 28.dp else 16.dp,
            animationSpec = if (reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
            label = "auth_btn_radius"
        )

        Box(
            modifier = Modifier
                .width(animatedWidth)
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(cornerRadius))
                .background(bgColor)
                .clickable(
                    enabled = enabled && !isLoading,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = ripple(color = tokens.onAccent.copy(alpha = 0.18f)),
                    onClick = {
                        haptics.light()
                        onClick()
                    }
                )
                .padding(horizontal = if (isLoading) 0.dp else 20.dp, vertical = 14.dp)
                .semantics {
                    contentDescription = if (isLoading) "Loading" else text
                }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = tokens.onAccent,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = text,
                    color = contentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Flat country selector row: flag, full name, dial code, chevron.
 */
@Composable
fun AuthCountryRow(
    selectedCountry: CountryDialCode,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val shape = RoundedCornerShape(14.dp)
    val surfaceColor = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF0D0D0D)
        else -> Color.White
    }
    val borderColor = if (tokens.isDark) Color(0xFF2E2E2E) else Color(0xFFD9D9D9)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.light()
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics {
                contentDescription = "Country ${selectedCountry.name}, ${selectedCountry.dialCode}. Double tap to change."
            }
            .testTag("country_picker_chip")
    ) {
        Text(
            text = selectedCountry.flag,
            fontSize = 22.sp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = selectedCountry.name,
            color = tokens.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = selectedCountry.dialCode,
            color = tokens.textSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Flat phone input field with libphonenumber AsYouTypeFormatter and example hint.
 */
@Composable
fun AuthPhoneNumberField(
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    selectedCountry: CountryDialCode,
    onInternationalCountryDetected: (CountryDialCode, String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    enabled: Boolean = true,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
    testTag: String = "phone_input"
) {
    val tokens = LocalGlassTokens.current
    var isFocused by remember { mutableStateOf(false) }

    val formattedValue = remember(phoneInput, selectedCountry.iso) {
        PhoneNumberHelper.formatAsYouType(selectedCountry.iso, phoneInput)
    }
    val exampleHint = remember(selectedCountry.iso, selectedCountry.sampleNumber) {
        PhoneNumberHelper.examplePhoneHint(selectedCountry.iso, selectedCountry.sampleNumber)
    }

    var textFieldValueState by remember {
        mutableStateOf(TextFieldValue(formattedValue, TextRange(formattedValue.length)))
    }
    if (textFieldValueState.text != formattedValue) {
        textFieldValueState = TextFieldValue(formattedValue, TextRange(formattedValue.length))
    }

    val shape = RoundedCornerShape(14.dp)
    val surfaceColor = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF0D0D0D)
        else -> Color.White
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> tokens.errorRed
            isFocused -> tokens.accentBlue
            else -> tokens.borderArchitectural
        },
        animationSpec = Motion.fastTween(),
        label = "phone_field_border"
    )
    val borderWidth = if (isFocused || isError) 1.5.dp else 1.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(surfaceColor)
            .border(borderWidth, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = selectedCountry.dialCode,
            color = tokens.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(tokens.borderArchitectural)
        )
        Spacer(modifier = Modifier.width(12.dp))

        BasicTextField(
            value = textFieldValueState,
            onValueChange = { next ->
                val rawText = next.text
                if (rawText.trim().startsWith("+")) {
                    val detected = PhoneNumberHelper.parseInternationalPaste(rawText)
                    if (detected != null) {
                        val (country, formattedNational) = detected
                        val nationalDigits = formattedNational.filter(Char::isDigit).take(15)
                        onInternationalCountryDetected(country, nationalDigits)
                        val display = PhoneNumberHelper.formatAsYouType(country.iso, nationalDigits)
                        textFieldValueState = TextFieldValue(display, TextRange(display.length))
                        return@BasicTextField
                    }
                }

                val prevText = textFieldValueState.text
                var nextDigits = rawText.filter(Char::isDigit).take(15)
                // If user backspaced a space/punctuation character added by the formatter, remove the last digit cleanly
                if (rawText.length < prevText.length && nextDigits == phoneInput.filter(Char::isDigit) && nextDigits.isNotEmpty()) {
                    nextDigits = nextDigits.dropLast(1)
                }

                val nextFormatted = PhoneNumberHelper.formatAsYouType(selectedCountry.iso, nextDigits)
                textFieldValueState = TextFieldValue(nextFormatted, TextRange(nextFormatted.length))
                onPhoneInputChange(nextDigits)
            },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = tokens.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp
            ),
            cursorBrush = SolidColor(tokens.accentBlue),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .semantics {
                    contentDescription = "Phone number input"
                }
                .testTag(testTag),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (formattedValue.isEmpty()) {
                        Text(
                            text = exampleHint,
                            color = tokens.textSecondary.copy(alpha = 0.62f),
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

/**
 * Six symmetric OTP digit boxes (48x56dp on standard screens), with blinking accent cursor,
 * paste filtering, light pop on digit entry, error flash, and sequential green wave on success.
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
            initialValue = 0.1f,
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
                        targetValue = 1.06f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
                    )
                    boxScales[idx].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
        } else if (code.isEmpty()) {
            boxScales.forEach { it.snapTo(1f) }
        }
        lastCodeLength = code.length
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = controller.shakeOffset.value.dp.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        val useExact48dp = maxWidth >= 328.dp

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
                .semantics {
                    contentDescription = "6-digit verification code input, ${code.length} of 6 digits entered"
                }
                .testTag("otp_code_hidden_input"),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = if (useExact48dp) 8.dp else 6.dp,
                        alignment = Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cellShape = RoundedCornerShape(12.dp)
                    val idleBg = when {
                        tokens.isOled -> Color(0xFF000000)
                        tokens.isDark -> Color(0xFF0D0D0D)
                        else -> Color.White
                    }
                    val idleBorder = if (tokens.isDark) Color(0xFF2E2E2E) else Color(0xFFD9D9D9)
                    val filledBorder = if (tokens.isDark) Color(0xFF666666) else Color(0xFF737373)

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
                                idleBg,
                                tokens.textPrimary.copy(alpha = 0.14f),
                                successProgress
                            )
                            errorProgress > 0.05f -> lerp(
                                idleBg,
                                tokens.errorRed.copy(alpha = 0.14f),
                                errorProgress
                            )
                            else -> idleBg
                        }

                        val cellBorderColor = when {
                            successProgress > 0.05f -> lerp(idleBorder, tokens.textPrimary, successProgress)
                            errorProgress > 0.05f -> lerp(idleBorder, tokens.errorRed, errorProgress)
                            isCurrentActive -> tokens.accentBlue
                            isFilled -> filledBorder
                            else -> idleBorder
                        }

                        val cellBorderWidth = if (isCurrentActive || successProgress > 0.1f || errorProgress > 0.1f) {
                            1.75.dp
                        } else {
                            1.dp
                        }

                        val sizeModifier = if (useExact48dp) {
                            Modifier.width(48.dp).heightIn(min = 56.dp)
                        } else {
                            Modifier.weight(1f).heightIn(min = 56.dp)
                        }

                        Box(
                            modifier = sizeModifier
                                .graphicsLayer {
                                    val s = boxScales[index].value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(cellShape)
                                .background(cellBg)
                                .border(
                                    width = cellBorderWidth,
                                    color = cellBorderColor,
                                    shape = cellShape
                                )
                                .semantics {
                                    contentDescription = if (char.isNotEmpty()) {
                                        "Digit ${index + 1}: $char"
                                    } else {
                                        "Digit ${index + 1}: empty"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (char.isNotEmpty()) {
                                Text(
                                    text = char,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                            } else if (isCurrentActive) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(24.dp)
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
 * Formats seconds into mm:ss (e.g. 30 -> "0:30").
 */
fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%d:%02d".format(m, s)
}

/**
 * Searchable ModalBottomSheet Country Picker (flag, name, dial code).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthCountryPickerSheet(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = when {
            tokens.isOled -> Color(0xFF000000)
            tokens.isDark -> Color(0xFF0D0D0D)
            else -> Color.White
        },
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "Choose country",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(48) },
                placeholder = { Text("Search country or code") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.textSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = tokens.textSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accentBlue,
                    unfocusedBorderColor = tokens.borderArchitectural,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("country_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredCountries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No countries match \"$searchQuery\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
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
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) tokens.accentBlue.copy(alpha = 0.12f) else Color.Transparent
                                )
                                .clickable(role = Role.Button) {
                                    haptics.light()
                                    onSelect(country)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Text(text = country.flag, fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = country.name,
                                color = tokens.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = country.dialCode,
                                color = if (isSelected) tokens.accentBlue else tokens.textSecondary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = tokens.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (index < filteredCountries.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet explaining WhatsApp code delivery tips when user taps "Did not get the code?".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthOtpHelpSheet(
    formattedPhone: String,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = when {
            tokens.isOled -> Color(0xFF000000)
            tokens.isDark -> Color(0xFF0D0D0D)
            else -> Color.White
        },
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Did not get the code?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "• WhatsApp can sometimes delay messages for up to a minute.\n" +
                    "• Check that $formattedPhone is registered and active on WhatsApp.\n" +
                    "• Make sure your phone has an active internet connection, then try again in a minute using Resend code.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Got it",
                        color = tokens.accentBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
