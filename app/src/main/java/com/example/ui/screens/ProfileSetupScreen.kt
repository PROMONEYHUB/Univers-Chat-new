package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameCheckUiState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.ui.auth.AuthContinueButton
import com.example.ui.auth.AuthStepTopBar
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PulseChatTheme

@Composable
fun ProfileSetupScreen(
    isBusy: Boolean,
    initialDisplayName: String = "",
    initialHandle: String = "",
    usernameCheckState: UsernameCheckUiState = UsernameCheckUiState(),
    errorMessage: String? = null,
    onUsernameChange: (String) -> Unit = {},
    onSubmitProfile: (displayName: String, handle: String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    var nameInput by rememberSaveable { mutableStateOf(initialDisplayName.take(60)) }
    var usernameInput by rememberSaveable { mutableStateOf(UsernameValidator.normalizeInput(initialHandle).take(24)) }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var usernameTouched by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !isBusy) {
        onSignOut()
    }

    LaunchedEffect(initialDisplayName) {
        if (nameInput.isBlank() && initialDisplayName.isNotBlank()) {
            nameInput = initialDisplayName.trim().take(60)
        }
    }

    LaunchedEffect(initialHandle) {
        val cleanInitial = UsernameValidator.normalizeInput(initialHandle)
        if (usernameInput.isBlank() && cleanInitial.isNotBlank()) {
            usernameInput = cleanInitial.take(24)
            onUsernameChange(cleanInitial)
        }
    }

    val trimmedName = nameInput.trim()
    val isNameValid = trimmedName.length in 1..60

    val cleanHandle = UsernameValidator.normalizeInput(usernameInput)
    val localValidation = UsernameValidator.validate(cleanHandle)
    val isCurrentCheckMatched = usernameCheckState.normalizedHandle == cleanHandle
    val effectiveAvailability = when {
        cleanHandle.isEmpty() -> UsernameAvailabilityState.IDLE
        localValidation is UsernameValidationResult.Invalid -> UsernameAvailabilityState.INVALID
        isCurrentCheckMatched -> usernameCheckState.state
        else -> UsernameAvailabilityState.CHECKING
    }

    val isUsernameReady = localValidation is UsernameValidationResult.Valid &&
        (effectiveAvailability == UsernameAvailabilityState.AVAILABLE ||
            effectiveAvailability == UsernameAvailabilityState.CURRENT_OWNED)

    val usernameStatusText = when {
        effectiveAvailability == UsernameAvailabilityState.INVALID ->
            (localValidation as? UsernameValidationResult.Invalid)?.reason
                ?: usernameCheckState.message
                ?: "Invalid username"
        cleanHandle.isEmpty() && usernameTouched ->
            "Invalid: username is required (3–20 characters)"
        cleanHandle.isEmpty() ->
            "3–20 chars: lowercase a–z, 0–9, _ (starts with a letter)"
        effectiveAvailability == UsernameAvailabilityState.CHECKING ->
            "Checking availability…"
        effectiveAvailability == UsernameAvailabilityState.AVAILABLE ->
            usernameCheckState.message ?: "@$cleanHandle is available"
        effectiveAvailability == UsernameAvailabilityState.CURRENT_OWNED ->
            "Current username"
        effectiveAvailability == UsernameAvailabilityState.TAKEN ->
            usernameCheckState.message ?: "@$cleanHandle is already taken"
        else ->
            "3–20 chars: lowercase a–z, 0–9, _ (starts with a letter)"
    }

    val isUsernameError = (usernameTouched && cleanHandle.isEmpty()) ||
        effectiveAvailability == UsernameAvailabilityState.INVALID ||
        effectiveAvailability == UsernameAvailabilityState.TAKEN

    val usernameStatusColor = when {
        isUsernameError -> tokens.errorRed
        effectiveAvailability == UsernameAvailabilityState.AVAILABLE ||
            effectiveAvailability == UsernameAvailabilityState.CURRENT_OWNED ->
            tokens.textPrimary
        else -> tokens.textSecondary
    }

    val cardSurface = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> tokens.surfaceElevated
        else -> Color(0xFFFFFFFF)
    }

    val canContinue = isNameValid && isUsernameReady && !isBusy

    val submit = {
        nameTouched = true
        usernameTouched = true
        if (canContinue) {
            haptics.success()
            onSubmitProfile(trimmedName, cleanHandle)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.accentBlue,
        unfocusedBorderColor = tokens.borderArchitectural,
        errorBorderColor = tokens.errorRed,
        focusedLabelColor = tokens.textPrimary,
        unfocusedLabelColor = tokens.textSecondary,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary,
        focusedContainerColor = when {
            tokens.isOled -> Color(0xFF000000)
            tokens.isDark -> Color(0xFF141414)
            else -> Color(0xFFF7F7F7)
        },
        unfocusedContainerColor = when {
            tokens.isOled -> Color(0xFF000000)
            tokens.isDark -> Color(0xFF141414)
            else -> Color(0xFFF7F7F7)
        },
        cursorColor = tokens.accentBlue
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AuthStepTopBar(
            onBack = onSignOut,
            backEnabled = !isBusy,
            backContentDescription = "Use a different phone number"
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
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .background(cardSurface, RoundedCornerShape(18.dp))
                    ) {
                        com.example.ui.components.UserAvatar(
                            name = trimmedName.ifBlank { "?" },
                            photoUrl = null,
                            size = 56.dp,
                            showPresence = false,
                            showGlassRing = true
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Set up your profile",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp
                            ),
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Choose how people see you on Bubble Chat.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily
                            ),
                            color = tokens.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardSurface, RoundedCornerShape(20.dp))
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                        .padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { next ->
                            nameTouched = true
                            nameInput = next.take(60)
                        },
                        label = { Text("Display name") },
                        placeholder = { Text("Your name") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = tokens.textSecondary
                            )
                        },
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (nameTouched && !isNameValid) {
                                        "Name must be 1 to 60 characters"
                                    } else {
                                        "1–60 characters"
                                    },
                                    color = if (nameTouched && !isNameValid) {
                                        tokens.errorRed
                                    } else {
                                        tokens.textSecondary
                                    }
                                )
                                Text(
                                    text = "${trimmedName.length}/60",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.textSecondary
                                )
                            }
                        },
                        isError = nameTouched && !isNameValid,
                        singleLine = true,
                        enabled = !isBusy,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_profile_name_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { next ->
                            usernameTouched = true
                            val lowered = next.lowercase().removePrefix("@").take(24)
                            usernameInput = lowered
                            onUsernameChange(lowered)
                        },
                        label = { Text("Username") },
                        placeholder = { Text("username") },
                        prefix = {
                            Text(
                                text = "@",
                                color = tokens.textSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AlternateEmail,
                                contentDescription = null,
                                tint = tokens.textSecondary
                            )
                        },
                        trailingIcon = {
                            when (effectiveAvailability) {
                                UsernameAvailabilityState.CHECKING -> {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = tokens.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                UsernameAvailabilityState.AVAILABLE,
                                UsernameAvailabilityState.CURRENT_OWNED -> {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Available",
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                UsernameAvailabilityState.TAKEN,
                                UsernameAvailabilityState.INVALID -> {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Unavailable or invalid",
                                        tint = tokens.errorRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                UsernameAvailabilityState.IDLE -> Unit
                            }
                        },
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = usernameStatusText,
                                    color = usernameStatusColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setup_profile_username_status")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${cleanHandle.length}/20",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.textSecondary
                                )
                            }
                        },
                        isError = isUsernameError,
                        singleLine = true,
                        enabled = !isBusy,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_profile_username_input")
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.errorRed,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_profile_error_text")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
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
                onClick = submit,
                enabled = canContinue,
                isLoading = isBusy,
                modifier = Modifier.widthIn(max = 440.dp),
                testTag = "setup_profile_continue_button"
            )
        }
    }
}

@Preview(name = "Profile Setup - Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun PreviewProfileSetupDark() {
    PulseChatTheme(darkTheme = true) {
        ProfileSetupScreen(
            isBusy = false,
            initialDisplayName = "Alex Rivera",
            initialHandle = "alex_rivera",
            usernameCheckState = UsernameCheckUiState(
                normalizedHandle = "alex_rivera",
                state = UsernameAvailabilityState.AVAILABLE,
                message = "@alex_rivera is available"
            ),
            onSubmitProfile = { _, _ -> },
            onSignOut = {}
        )
    }
}

@Preview(name = "Profile Setup - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun PreviewProfileSetupLight() {
    PulseChatTheme(darkTheme = false) {
        ProfileSetupScreen(
            isBusy = false,
            initialDisplayName = "Alex Rivera",
            initialHandle = "alex_rivera",
            usernameCheckState = UsernameCheckUiState(
                normalizedHandle = "alex_rivera",
                state = UsernameAvailabilityState.AVAILABLE,
                message = "@alex_rivera is available"
            ),
            onSubmitProfile = { _, _ -> },
            onSignOut = {}
        )
    }
}
