package com.example.ui.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun ProfileQrScannerScreen(
    onResolveHandleToUid: (String, (String?, String?) -> Unit) -> Unit,
    onUserResolved: (uid: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberIosHaptics()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var isResolving by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var lastHandledRaw by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }

    val handleDetectedQr: (String) -> Unit = { raw ->
        if (raw != lastHandledRaw && !isResolving) {
            val parsedHandle = ProfileQrUtils.parseHandleFromUriOrQr(raw)
            if (parsedHandle == null) {
                haptics.lightTap()
                statusError = "Not a valid Bubble Chat profile QR code"
                lastHandledRaw = raw
            } else {
                haptics.impactMedium()
                lastHandledRaw = raw
                isResolving = true
                statusError = null
                onResolveHandleToUid(parsedHandle) { uid, err ->
                    isResolving = false
                    if (!uid.isNullOrBlank()) {
                        onUserResolved(uid)
                    } else {
                        statusError = err ?: "User @$parsedHandle not found"
                    }
                }
            }
        }
    }

    val galleryScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { galleryScanner.close() }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                InputImage.fromFilePath(context, uri)
            }.onSuccess { inputImage ->
                isResolving = true
                statusError = null
                galleryScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        isResolving = false
                        val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                        if (raw != null) {
                            lastHandledRaw = null
                            handleDetectedQr(raw)
                        } else {
                            statusError = "No QR code found in the selected photo"
                        }
                    }
                    .addOnFailureListener {
                        isResolving = false
                        statusError = "Could not scan the selected photo"
                    }
            }.onFailure {
                statusError = "Unable to open selected photo"
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF000000),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            if (!hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF0A0A0A),
                        border = BorderStroke(1.dp, Color(0xFF262626)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color(0xFF161616), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "Camera access needed",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFFFFFFFF),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Allow camera access to scan a Bubble Chat QR code, or import one from your photos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB3B3B3),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFFFFFF),
                                    contentColor = Color(0xFF000000)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("qr_request_camera_permission")
                            ) {
                                Text(
                                    text = "Allow camera",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF333333)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("qr_permission_pick_gallery")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan from photos", color = Color(0xFFFFFFFF))
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF262626)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Open app settings", color = Color(0xFFB3B3B3))
                            }
                        }
                    }
                }
            } else {
                CameraQrPreviewBox(
                    lifecycleOwner = lifecycleOwner,
                    isPaused = isResolving,
                    torchEnabled = torchEnabled,
                    onFlashAvailability = { available -> hasFlashUnit = available },
                    onQrDetected = handleDetectedQr
                )

                // Monochrome viewfinder cutout with corner brackets and animated scan beam
                ScannerViewfinderOverlay(
                    isPaused = isResolving || statusError != null,
                    modifier = Modifier.fillMaxSize()
                )

                // Bottom feedback & quick actions
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedVisibility(
                        visible = isResolving,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(140))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xE60A0A0A),
                            border = BorderStroke(1.dp, Color(0xFF333333))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Opening profile…",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFFFFFF)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isResolving && statusError != null,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(140))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xF20A0A0A),
                            border = BorderStroke(1.dp, Color(0xFFFFFFFF))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFFFFFFF),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = statusError.orEmpty(),
                                        color = Color(0xFFFFFFFF),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Button(
                                    onClick = {
                                        haptics.lightTap()
                                        lastHandledRaw = null
                                        statusError = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFFFFFF),
                                        contentColor = Color(0xFF000000)
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("qr_scan_again_button")
                                ) {
                                    Text(
                                        text = "Scan again",
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isResolving && statusError == null,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(140))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC0A0A0A),
                            border = BorderStroke(1.dp, Color(0xFF2E2E2E))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = null,
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Align QR code inside frame",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFFFFFF)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xE6141414),
                            border = BorderStroke(1.dp, Color(0xFF333333)),
                            onClick = {
                                haptics.lightTap()
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("qr_pick_from_gallery")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = "Scan QR from photos",
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "From photos",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFFFFFF)
                                )
                            }
                        }

                        if (hasFlashUnit) {
                            Surface(
                                shape = CircleShape,
                                color = if (torchEnabled) Color(0xFFFFFFFF) else Color(0xE6141414),
                                border = BorderStroke(1.dp, if (torchEnabled) Color(0xFFFFFFFF) else Color(0xFF333333)),
                                onClick = {
                                    haptics.lightTap()
                                    torchEnabled = !torchEnabled
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("qr_torch_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                        contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                                        tint = if (torchEnabled) Color(0xFF000000) else Color(0xFFFFFFFF),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating monochrome top bar over both camera and permission views
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onBack()
                    },
                    modifier = Modifier.testTag("qr_scanner_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFFFFFFFF)
                    )
                }
                Text(
                    text = "Scan QR code",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = Color(0xFFFFFFFF)
                )
            }
        }
    }
}

@Composable
private fun ScannerViewfinderOverlay(
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "qr_scan_beam")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_beam_y"
    )

    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val frameSize = size.minDimension * 0.68f
        val left = (size.width - frameSize) / 2f
        val top = (size.height - frameSize) / 2f - size.height * 0.04f
        val cornerRadius = 22.dp.toPx()
        val bracketLen = 32.dp.toPx()
        val strokeW = 3.5.dp.toPx()

        // Dimmed outer scrim
        drawRect(color = Color(0x8C000000))

        // Clear rounded window cutout
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            blendMode = BlendMode.Clear
        )

        // Subtle frame outline
        drawRoundRect(
            color = Color(0x40FFFFFF),
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.dp.toPx())
        )

        // Sharp monochrome corner brackets
        val bracketColor = Color(0xFFFFFFFF)
        val r = cornerRadius
        val rect = Rect(left, top, left + frameSize, top + frameSize)

        // Top-left
        drawLine(bracketColor, Offset(rect.left + r, rect.top), Offset(rect.left + bracketLen + r * 0.4f, rect.top), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.left, rect.top + r), Offset(rect.left, rect.top + bracketLen + r * 0.4f), strokeW, StrokeCap.Round)
        // Top-right
        drawLine(bracketColor, Offset(rect.right - r, rect.top), Offset(rect.right - bracketLen - r * 0.4f, rect.top), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right, rect.top + r), Offset(rect.right, rect.top + bracketLen + r * 0.4f), strokeW, StrokeCap.Round)
        // Bottom-left
        drawLine(bracketColor, Offset(rect.left + r, rect.bottom), Offset(rect.left + bracketLen + r * 0.4f, rect.bottom), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.left, rect.bottom - r), Offset(rect.left, rect.bottom - bracketLen - r * 0.4f), strokeW, StrokeCap.Round)
        // Bottom-right
        drawLine(bracketColor, Offset(rect.right - r, rect.bottom), Offset(rect.right - bracketLen - r * 0.4f, rect.bottom), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right, rect.bottom - r), Offset(rect.right, rect.bottom - bracketLen - r * 0.4f), strokeW, StrokeCap.Round)

        // Animated scan beam
        if (!isPaused) {
            val beamY = rect.top + frameSize * beamProgress
            val inset = 18.dp.toPx()
            drawLine(
                color = Color(0xCCFFFFFF),
                start = Offset(rect.left + inset, beamY),
                end = Offset(rect.right - inset, beamY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrPreviewBox(
    lifecycleOwner: LifecycleOwner,
    isPaused: Boolean,
    torchEnabled: Boolean,
    onFlashAvailability: (Boolean) -> Unit,
    onQrDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val currentIsPaused by rememberUpdatedState(isPaused)
    val currentOnQrDetected by rememberUpdatedState(onQrDetected)
    val currentOnFlashAvailability by rememberUpdatedState(onFlashAvailability)
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    LaunchedEffect(boundCamera, torchEnabled) {
        boundCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null

        val listener = Runnable {
            runCatching {
                provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || currentIsPaused) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val inputImage = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )
                    scanner.process(inputImage)
                        .addOnSuccessListener { barcodes ->
                            val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                            if (!raw.isNullOrBlank()) {
                                currentOnQrDetected(raw)
                            }
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                }
                provider?.unbindAll()
                val cam = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
                boundCamera = cam
                currentOnFlashAvailability(cam?.cameraInfo?.hasFlashUnit() == true)
            }
        }
        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { provider?.unbindAll() }
            runCatching { scanner.close() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}
