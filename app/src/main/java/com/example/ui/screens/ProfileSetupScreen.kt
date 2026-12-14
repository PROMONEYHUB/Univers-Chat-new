package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassSurface
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens

@Composable
fun ProfileSetupScreen(
    isBusy: Boolean,
    errorMessage: String? = null,
    onSubmitName: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    var nameInput by rememberSaveable { mutableStateOf("") }
    var touched by rememberSaveable { mutableStateOf(false) }

    val trimmedName = nameInput.trim()
    val isNameValid = trimmedName.length in 1..60

    val submit = {
        touched = true
        if (isNameValid && !isBusy) {
            haptics.success()
            onSubmitName(trimmedName)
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
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(30.dp),
            blurRadius = 20.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = trimmedName.ifBlank { "?" },
                    photoUrl = null,
                    size = 76.dp,
                    showPresence = false,
                    showGlassRing = true
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Set up your profile",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enter your name (1–60 characters) so people know who they are chatting with.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { next ->
                        nameInput = next.take(60)
                    },
                    label = { Text("Your name") },
                    placeholder = { Text("e.g. Alex Rivera") },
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
                                text = when {
                                    !errorMessage.isNullOrBlank() -> errorMessage
                                    touched && !isNameValid -> "Name must be 1 to 60 characters"
                                    else -> "Required before opening chats"
                                },
                                color = if (!errorMessage.isNullOrBlank() || (touched && !isNameValid)) {
                                    tokens.errorRed
                                } else {
                                    tokens.textSecondary
                                }
                            )
                            Text(
                                text = "${trimmedName.length}/60",
                                color = tokens.textSecondary
                            )
                        }
                    },
                    isError = !errorMessage.isNullOrBlank() || (touched && !isNameValid),
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.accentBlue,
                        unfocusedBorderColor = tokens.borderMid.copy(alpha = 0.6f),
                        errorBorderColor = tokens.errorRed,
                        focusedLabelColor = tokens.accentCyan,
                        unfocusedLabelColor = tokens.textSecondary,
                        focusedTextColor = tokens.textPrimary,
                        unfocusedTextColor = tokens.textPrimary,
                        cursorColor = tokens.accentBlue
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_profile_name_input")
                )

                Spacer(modifier = Modifier.height(22.dp))

                val canContinue = isNameValid && !isBusy
                GlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = tokens.accentBlue,
                    tintAlpha = if (canContinue) {
                        if (tokens.isDark) 0.56f else 0.88f
                    } else {
                        if (tokens.isDark) 0.16f else 0.25f
                    },
                    highlighted = canContinue,
                    highlightColor = tokens.accentCyan,
                    enableBlur = false,
                    shadowElevation = if (canContinue) 8.dp else 0.dp,
                    pressScale = if (canContinue) 0.97f else null,
                    enabled = canContinue,
                    onClick = { submit() },
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .alpha(if (canContinue) 1f else 0.55f)
                        .testTag("setup_profile_continue_button")
                ) {
                    if (isBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Saving…",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Continue",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = onSignOut,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("setup_profile_sign_out_button")
                ) {
                    Text(
                        text = "Use a different phone number",
                        color = tokens.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
