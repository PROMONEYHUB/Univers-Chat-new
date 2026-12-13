package com.example.ui.auth

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * State machine for the OTP verification sequence:
 * Entering -> Verifying -> Merging -> Checkmark -> Done
 */
sealed class OtpVerificationState {
    object Entering : OtpVerificationState()
    object Verifying : OtpVerificationState()
    object Merging : OtpVerificationState()
    object Checkmark : OtpVerificationState()
    object Done : OtpVerificationState()
}

/**
 * Suggested timing constants for the 60fps verification success animation sequence.
 */
object TossOtpTiming {
    const val PHASE_1_FADE_OUT_MS = 250L        // (0-250ms) Fade out keyboard & screen other elements
    const val PHASE_2_BOX_FADE_MS = 300L        // (150-450ms) Boxes lose borders & fade backgrounds
    const val PHASE_3_DIGIT_MERGE_MS = 400L     // (300-700ms) Digits slide together into centered text & scale 1.0 -> 1.6
    const val PHASE_4_TEXT_MORPH_MS = 300L      // (700-1000ms) Text scales 1.6 -> 0 and fades while circle grows
    const val PHASE_5_CHECKMARK_MS = 500L       // (900-1400ms) White checkmark draws (0 -> 1) as circle springs
    const val PHASE_6_LABEL_FADE_MS = 400L      // (1200-1600ms) "Successfully verified!" text fades in & slides up 16dp
    const val PHASE_7_SETTLE_DELAY_MS = 800L    // Pause before navigating to next screen
}

/**
 * State and transition driver for the OTP verification screen.
 * Drives all animations using 60fps graphicsLayer/DrawScope updates.
 */
class TossOtpAnimationController(
    val coroutineScope: CoroutineScope,
    val context: Context,
    val hapticFeedback: HapticFeedback
) {
    var state: OtpVerificationState by mutableStateOf(OtpVerificationState.Entering)
        private set

    // Phase 1: Screen elements alpha (1 -> 0)
    val surroundingUiAlpha = Animatable(1f)

    // Phase 2: Box borders & background alpha (1 -> 0)
    val boxBorderBgAlpha = Animatable(1f)

    // Phase 3: Digits merge horizontal displacement fraction (0 -> 1)
    val digitMergeProgress = Animatable(0f)

    // Phase 3: Digits scale (1.0 -> 1.6)
    val digitScale = Animatable(1f)

    // Phase 4: Digits morph & dissolve (0 -> 1, scales 1.6 -> 0 and fades)
    val digitDissolve = Animatable(0f)

    // Phase 5: Circle spring scale (0 -> 1 with overshoot)
    val circleScale = Animatable(0f)

    // Phase 5: PathMeasure checkmark draw fraction (0 -> 1)
    val checkmarkProgress = Animatable(0f)

    // Phase 6: Success label alpha & offset Y (16dp -> 0dp)
    val successLabelAlpha = Animatable(0f)
    val successLabelOffsetY = Animatable(16f)

    // Per-box sequential green turn-on progress (0f -> 1f left-to-right on success)
    val boxSuccessProgress = List(6) { Animatable(0f) }

    // Screen cross-fade out alpha when transitioning cleanly into Chats
    val crossFadeOutAlpha = Animatable(1f)

    // Wrong code shake & error flash
    val shakeOffset = Animatable(0f)
    val errorFlash = Animatable(0f)

    val focusRequester = FocusRequester()

    /**
     * Checks if the system has reduced motion / animator duration scale set to 0.
     */
    fun isReducedMotion(): Boolean {
        return runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    fun onVerificationStarted() {
        if (state == OtpVerificationState.Entering) {
            state = OtpVerificationState.Verifying
        }
    }

    /**
     * Liquid Glass OTP success sequence:
     * 1. Boxes turn emerald green sequentially left-to-right (0..5) with tactile confirm haptic
     * 2. "Verified" glass pill glides in
     * 3. Smooth cross-fade into the next screen
     */
    fun onVerificationSuccess(onNavigateNext: () -> Unit) {
        if (state == OtpVerificationState.Merging || state == OtpVerificationState.Checkmark || state == OtpVerificationState.Done) {
            return
        }

        coroutineScope.launch {
            if (isReducedMotion()) {
                state = OtpVerificationState.Done
                boxSuccessProgress.forEach { it.snapTo(1f) }
                successLabelAlpha.snapTo(1f)
                successLabelOffsetY.snapTo(0f)
                delay(220L)
                onNavigateNext()
                return@launch
            }

            state = OtpVerificationState.Checkmark
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)

            // Turn boxes green one after the other (left-to-right sequential wave)
            for (i in 0 until 6) {
                launch {
                    boxSuccessProgress[i].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                delay(70L)
            }

            // Show verified indicator cleanly
            state = OtpVerificationState.Done
            launch {
                successLabelAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                )
            }
            launch {
                successLabelOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                )
            }

            delay(360L)

            // Smooth cross-fade into the authenticated app
            crossFadeOutAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            )
            onNavigateNext()
        }
    }

    /**
     * Wrong code path: shake the boxes horizontally with haptic buzz and soft red glow, then clear & refocus.
     */
    fun onVerificationFailed(onClearCode: () -> Unit) {
        state = OtpVerificationState.Entering
        coroutineScope.launch {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)

            // Soft red glow flash
            launch {
                errorFlash.snapTo(1f)
                delay(260L)
                errorFlash.animateTo(0f, tween(380, easing = LinearEasing))
            }

            // Horizontal shake (3 cycles)
            if (!isReducedMotion()) {
                shakeOffset.animateTo(16f, tween(38, easing = LinearEasing))
                shakeOffset.animateTo(-16f, tween(46, easing = LinearEasing))
                shakeOffset.animateTo(12f, tween(46, easing = LinearEasing))
                shakeOffset.animateTo(-12f, tween(46, easing = LinearEasing))
                shakeOffset.animateTo(7f, tween(40, easing = LinearEasing))
                shakeOffset.animateTo(-7f, tween(40, easing = LinearEasing))
                shakeOffset.animateTo(0f, tween(36, easing = LinearEasing))
            }

            onClearCode()
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun reset() {
        coroutineScope.launch {
            state = OtpVerificationState.Entering
            surroundingUiAlpha.snapTo(1f)
            boxBorderBgAlpha.snapTo(1f)
            digitMergeProgress.snapTo(0f)
            digitScale.snapTo(1f)
            digitDissolve.snapTo(0f)
            circleScale.snapTo(0f)
            checkmarkProgress.snapTo(0f)
            successLabelAlpha.snapTo(0f)
            successLabelOffsetY.snapTo(16f)
            boxSuccessProgress.forEach { it.snapTo(0f) }
            crossFadeOutAlpha.snapTo(1f)
            shakeOffset.snapTo(0f)
            errorFlash.snapTo(0f)
        }
    }
}

@Composable
fun rememberTossOtpAnimationController(): TossOtpAnimationController {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    return remember {
        TossOtpAnimationController(coroutineScope, context, hapticFeedback)
    }
}

/**
 * 60fps Toss OTP Digit Stage:
 * Displays the 6 interactive input boxes, tracks individual coordinates onGloballyPositioned,
 * and renders the morphing digit merge -> checkmark bloom animation.
 */
@Composable
fun TossOtpDigitStage(
    code: String,
    enabled: Boolean,
    onCodeChange: (String) -> Unit,
    controller: TossOtpAnimationController,
    brandPrimaryColor: Color,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    // Automatically hide keyboard when verification success starts
    LaunchedEffect(controller.state) {
        if (controller.state != OtpVerificationState.Entering) {
            keyboardController?.hide()
        }
    }

    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val boxCenters = remember { FloatArray(6) { 0f } }

    val errorColor = MaterialTheme.colorScheme.error
    val defaultBorderColor = MaterialTheme.colorScheme.outlineVariant
    val focusedBorderColor = MaterialTheme.colorScheme.onSurface
    val defaultContainerColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = controller.shakeOffset.value.dp.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        // Hidden BasicTextField capturing keyboard inputs
        BasicTextField(
            value = code,
            onValueChange = { updated ->
                if (controller.state == OtpVerificationState.Entering) {
                    onCodeChange(updated)
                }
            },
            enabled = enabled && controller.state == OtpVerificationState.Entering,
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
                .testTag("toss_otp_hidden_input"),
            decorationBox = {
                // 6 OTP Boxes Row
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
                        val isFocusedCell = index == code.length.coerceAtMost(5) && code.length < 6

                        // Normal vs error flash border
                        val baseBorder = when {
                            char.isNotEmpty() -> focusedBorderColor
                            isFocusedCell -> focusedBorderColor.copy(alpha = 0.65f)
                            else -> defaultBorderColor
                        }
                        val animatedBorderColor = androidx.compose.ui.graphics.lerp(
                            baseBorder,
                            errorColor,
                            controller.errorFlash.value
                        ).copy(alpha = (if (char.isNotEmpty() || isFocusedCell) 1f else 0.5f) * controller.boxBorderBgAlpha.value)

                        val baseContainer = defaultContainerColor.copy(
                            alpha = if (char.isNotEmpty()) 0.85f else 0.55f
                        )
                        val animatedContainerColor = androidx.compose.ui.graphics.lerp(
                            baseContainer,
                            errorColor.copy(alpha = 0.18f),
                            controller.errorFlash.value
                        ).copy(alpha = (if (char.isNotEmpty()) 0.85f else 0.55f) * controller.boxBorderBgAlpha.value)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .onGloballyPositioned { boxCoords ->
                                    val pos = boxCoords.positionInParent()
                                    boxCenters[index] = pos.x + (boxCoords.size.width / 2f)
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(animatedContainerColor)
                                .border(
                                    width = if (isFocusedCell || char.isNotEmpty()) 1.4.dp else 0.8.dp,
                                    color = animatedBorderColor,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Compute slide displacement towards shared center
                            val containerCenterX = rowWidthPx / 2f
                            val charSpacingPx = 18.dp.value * (rowWidthPx / 360f).coerceIn(0.85f, 1.4f)
                            val targetCenterX = containerCenterX + (index - 2.5f) * charSpacingPx
                            val deltaX = targetCenterX - boxCenters[index]

                            // Digit text with 60fps graphicsLayer animation
                            Text(
                                text = char,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.graphicsLayer {
                                    translationX = deltaX * controller.digitMergeProgress.value
                                    val currentScale = controller.digitScale.value * (1f - controller.digitDissolve.value).coerceAtLeast(0f)
                                    scaleX = currentScale
                                    scaleY = currentScale
                                    alpha = (1f - controller.digitDissolve.value).coerceIn(0f, 1f)
                                }
                            )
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
                            color = brandPrimaryColor,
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

                // "Successfully verified!" text sliding up 16dp and fading in (Phase 6)
                Text(
                    text = "Successfully verified!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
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
 * Interactive Preview demonstrating the Toss OTP verification success sequence
 * as well as wrong-code shake recovery.
 */
@Preview(showBackground = true, widthDp = 380, heightDp = 640)
@Composable
fun TossOtpSuccessAnimationPreview() {
    MaterialTheme {
        val controller = rememberTossOtpAnimationController()
        var code by remember { mutableStateOf("942081") }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Toss OTP Verification",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer {
                        alpha = controller.surroundingUiAlpha.value
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Enter 6-digit verification code",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        alpha = controller.surroundingUiAlpha.value
                    }
                )

                Spacer(modifier = Modifier.height(28.dp))

                TossOtpDigitStage(
                    code = code,
                    enabled = true,
                    onCodeChange = { code = it },
                    controller = controller,
                    brandPrimaryColor = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(36.dp))

                // Interactive Controls for replay and simulation
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = controller.surroundingUiAlpha.value
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            code = "942081"
                            controller.onVerificationSuccess {
                                // Reset for preview replay
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("▶ Play Success Sequence", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            controller.onVerificationFailed {
                                code = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("⚡ Simulate Wrong Code", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            code = "942081"
                            controller.reset()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("↺ Reset State", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
