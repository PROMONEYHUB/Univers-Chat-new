package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InstrumentSerifFontFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.privacy.AngleLowPassFilter
import com.example.privacy.GravityVector
import com.example.privacy.TiltApplyTo
import com.example.privacy.TiltCalibrationAccumulator
import com.example.privacy.TiltHysteresisStateMachine
import com.example.privacy.TiltSensitivity
import com.example.privacy.TiltSensorMonitor
import com.example.privacy.TiltSensorSource
import com.example.ui.components.GlassSurface
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val METER_MAX_DEGREES = 60f

/**
 * Full-screen dark overlay shown when Tilt protection triggers on a protected screen.
 * Uses a plain 100ms fade-in and 150ms fade-out (also respects reduce motion).
 * Applies statusBarsPadding() and imePadding() so the status bar and keyboard are NOT covered.
 */
@Composable
fun TiltProtectionOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val blockInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(durationMillis = 100)),
            exit = fadeOut(animationSpec = tween(durationMillis = 150)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF70A0D12))
                    .clickable(
                        interactionSource = blockInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("tilt_protection_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.tilt_back_to_view),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.tilt_back_to_view),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
internal fun TiltProtectionScreen(
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    sensitivity: TiltSensitivity,
    onSelectSensitivity: (TiltSensitivity) -> Unit,
    applyTo: TiltApplyTo,
    onSelectApplyTo: (TiltApplyTo) -> Unit,
    baselineVector: GravityVector?,
    onSaveBaseline: (GravityVector) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val scrollState = rememberScrollState()

    val sensorMonitor = remember(context) { TiltSensorMonitor(context) }
    val angleFilter = remember { AngleLowPassFilter() }
    val hysteresis = remember { TiltHysteresisStateMachine() }
    val calibrationAccumulator = remember { TiltCalibrationAccumulator() }

    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isCalibrating by remember { mutableStateOf(false) }
    var calibrationProgress by remember { mutableFloatStateOf(0f) }
    var calibrationError by remember { mutableStateOf<String?>(null) }
    var calibrationSampleCount by remember { mutableIntStateOf(0) }

    var liveAngleDegrees by remember { mutableFloatStateOf(0f) }
    var previewHidden by remember { mutableStateOf(false) }
    var hasLiveSample by remember { mutableStateOf(false) }

    // Keep lifecycle state synced so sensors strictly unregister on onPause
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    sensorMonitor.stop()
                    angleFilter.reset()
                    hysteresis.reset()
                    previewHidden = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorMonitor.stop()
        }
    }

    // Reset hysteresis when user changes baseline or sensitivity
    LaunchedEffect(baselineVector, sensitivity) {
        angleFilter.reset()
        hysteresis.reset()
        previewHidden = false
    }

    // Live sensor listener for the Test meter & Calibration (only while resumed on this screen)
    DisposableEffect(
        isResumed,
        sensorMonitor.isAvailable,
        baselineVector,
        sensitivity,
        isCalibrating
    ) {
        val shouldListen = isResumed && sensorMonitor.isAvailable && (isCalibrating || baselineVector != null)
        if (!shouldListen) {
            sensorMonitor.stop()
            hasLiveSample = false
            return@DisposableEffect onDispose {}
        }

        val started = sensorMonitor.start { vector ->
            if (isCalibrating) {
                calibrationAccumulator.add(vector)
                calibrationSampleCount = calibrationAccumulator.sampleCount
            }
            val base = baselineVector
            if (base != null) {
                val rawAngle = vector.tiltAngleDegrees(base)
                val smoothed = angleFilter.filter(rawAngle)
                liveAngleDegrees = smoothed
                previewHidden = hysteresis.update(
                    angleDegrees = smoothed,
                    thresholdDegrees = sensitivity.thresholdDegrees,
                    nowMs = SystemClock.elapsedRealtime()
                )
                hasLiveSample = true
            }
        }
        if (!started) {
            hasLiveSample = false
        }

        onDispose {
            sensorMonitor.stop()
        }
    }

    // Drive the 2-second calibration progress ring strictly while resumed
    LaunchedEffect(isCalibrating, isResumed) {
        if (!isCalibrating) return@LaunchedEffect
        if (!isResumed) {
            isCalibrating = false
            calibrationProgress = 0f
            calibrationAccumulator.reset()
            calibrationSampleCount = 0
            return@LaunchedEffect
        }

        calibrationError = null
        calibrationAccumulator.reset()
        calibrationSampleCount = 0
        calibrationProgress = 0f
        val startMs = SystemClock.elapsedRealtime()
        val durationMs = TiltCalibrationAccumulator.CALIBRATION_DURATION_MS

        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - startMs
            calibrationProgress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= durationMs) break
            delay(16L)
        }

        val result = calibrationAccumulator.computeBaseline()
        isCalibrating = false
        calibrationProgress = 0f
        if (result != null) {
            onSaveBaseline(result)
            haptics.success()
        } else {
            calibrationError = "No sensor readings received. Keep your phone steady and try again."
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxSize()
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(bottom = 112.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("tilt_protection_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.chat_back_desc),
                        tint = tokens.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.tilt_protection_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = InstrumentSerifFontFamily,
                        fontSize = 28.sp
                    ),
                    fontWeight = FontWeight.Normal,
                    color = tokens.textPrimary
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid)

            if (!sensorMonitor.isAvailable) {
                GlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 2.dp,
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("tilt_unavailable_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(tokens.errorRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ScreenLockRotation,
                                contentDescription = null,
                                tint = tokens.errorRed,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Sensor unavailable",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.tilt_unavailable_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                return@Column
            }

            // Main switch card
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                SettingsSwitchRow(
                    icon = Icons.Outlined.ScreenLockRotation,
                    title = stringResource(R.string.tilt_protection_title),
                    subtitle = if (enabled && baselineVector == null) {
                        "Calibrate your reading angle below to activate"
                    } else if (enabled) {
                        "Active on ${applyTo.label.lowercase()} • ${sensitivity.label} (${sensitivity.thresholdDegrees.roundToInt()}°)"
                    } else {
                        "Off — content stays visible at any angle"
                    },
                    checked = enabled,
                    onCheckedChange = {
                        haptics.lightTap()
                        onToggleEnabled(it)
                    },
                    modifier = Modifier.testTag("tilt_protection_switch")
                )
            }

            // Calibration card
            SettingsSectionLabel("Reading position")
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (baselineVector != null) {
                                        tokens.successGreen.copy(alpha = 0.16f)
                                    } else {
                                        tokens.accentBlue.copy(alpha = 0.14f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (baselineVector != null) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.ScreenRotation
                                },
                                contentDescription = null,
                                tint = if (baselineVector != null) tokens.successGreen else tokens.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (baselineVector != null) "Calibrated" else "Not calibrated",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (baselineVector != null) {
                                    "Saved on this device. Recalibrate anytime."
                                } else {
                                    "Hold your phone how you normally read for 2 seconds."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    if (!calibrationError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = calibrationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.errorRed
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            haptics.lightTap()
                            isCalibrating = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tilt_calibrate_button")
                    ) {
                        Text(
                            text = if (baselineVector != null) "Recalibrate" else "Calibrate",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Sensitivity
            SettingsSectionLabel("Sensitivity")
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TiltSensitivity.entries.forEach { option ->
                            val selected = option == sensitivity
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) tokens.accentBlue else tokens.textPrimary.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.tick()
                                        onSelectSensitivity(option)
                                    }
                                    .testTag("tilt_sensitivity_${option.key}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else tokens.textPrimary
                                    )
                                    Text(
                                        text = "${option.thresholdDegrees.roundToInt()}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White.copy(alpha = 0.85f) else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Hides after 150ms above threshold. Shows again after 200ms below ${(sensitivity.thresholdDegrees - 8f).roundToInt()}°.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Apply to
            SettingsSectionLabel("Apply to")
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TiltApplyTo.entries.forEach { option ->
                            val selected = option == applyTo
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) tokens.accentBlue else tokens.textPrimary.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.tick()
                                        onSelectApplyTo(option)
                                    }
                                    .testTag("tilt_apply_${option.key}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (applyTo) {
                            TiltApplyTo.ALL_CHATS -> "Protects the Chats list, open chats, and Locked chats. Voice and video calls are never covered."
                            TiltApplyTo.HIDDEN_CHATS -> "Protects only your Locked / Hidden chats folder and conversations inside it."
                            TiltApplyTo.WHOLE_APP -> "Protects every screen except Tilt protection settings and active calls."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Live Test Meter
            SettingsSectionLabel("Test")
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("tilt_test_meter_card")
            ) {
                val threshold = sensitivity.thresholdDegrees
                val displayedAngle = if (baselineVector != null && hasLiveSample) liveAngleDegrees else 0f
                val isOverThreshold = displayedAngle > threshold
                val fillFraction = (displayedAngle / METER_MAX_DEGREES).coerceIn(0f, 1f)
                val thresholdFraction = (threshold / METER_MAX_DEGREES).coerceIn(0f, 1f)
                val barColor = if (isOverThreshold) tokens.errorRed else tokens.successGreen

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = if (isOverThreshold) tokens.errorRed else tokens.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (baselineVector == null) "Calibrate to test" else "${displayedAngle.roundToInt()}°",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isOverThreshold) tokens.errorRed else tokens.textPrimary,
                                modifier = Modifier.testTag("tilt_meter_angle_text")
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (previewHidden) {
                                tokens.errorRed.copy(alpha = 0.16f)
                            } else {
                                tokens.successGreen.copy(alpha = 0.16f)
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = if (previewHidden) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = null,
                                    tint = if (previewHidden) tokens.errorRed else tokens.successGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (previewHidden) "Hidden" else "Visible",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (previewHidden) tokens.errorRed else tokens.successGreen
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        val trackWidth = maxWidth
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(tokens.textPrimary.copy(alpha = 0.1f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fillFraction)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = (trackWidth * thresholdFraction) - 1.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(tokens.textPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "0°",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                        Text(
                            text = "Threshold: ${threshold.roundToInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isOverThreshold) tokens.errorRed else tokens.textSecondary
                        )
                        Text(
                            text = "${METER_MAX_DEGREES.roundToInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sensor source: ${
                            when (sensorMonitor.source) {
                                TiltSensorSource.GRAVITY -> "Gravity sensor (live)"
                                TiltSensorSource.ACCELEROMETER_FALLBACK -> "Accelerometer with low-pass filter (α=0.8)"
                                TiltSensorSource.NONE -> "Unavailable"
                            }
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Honest disclaimer
            GlassSurface(
                shape = RoundedCornerShape(18.dp),
                enableBlur = false,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = tokens.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.tilt_privacy_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Short real-phone test checklist
            SettingsSectionLabel("Real-phone test checklist")
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val items = listOf(
                        "1. Hold your phone normally and tap Calibrate (wait for the 2s ring).",
                        "2. Tilt sideways past the threshold and confirm the Test bar turns red and switches to Hidden.",
                        "3. Tilt back slowly and confirm it returns to Visible below threshold minus 8° without flicker.",
                        "4. Turn Tilt protection on, open a chat, tilt away, and verify status bar and keyboard stay visible.",
                        "5. Force-close and reopen the app to verify settings and calibration persist.",
                        "6. Start a voice or video call and confirm tilting never covers the call screen."
                    )
                    items.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (isCalibrating) {
        val ringTrackColor = tokens.textPrimary.copy(alpha = 0.14f)
        val ringAccentColor = tokens.accentBlue
        AlertDialog(
            onDismissRequest = {
                isCalibrating = false
                calibrationProgress = 0f
                calibrationAccumulator.reset()
            },
            title = {
                Text(
                    text = "Hold steady to calibrate",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 9.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            drawArc(
                                color = ringTrackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringAccentColor,
                                startAngle = -90f,
                                sweepAngle = 360f * calibrationProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(calibrationProgress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Keep holding the phone the way you normally read for 2 seconds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (calibrationSampleCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Capturing orientation…",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentBlue
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = {
                        isCalibrating = false
                        calibrationProgress = 0f
                        calibrationAccumulator.reset()
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
