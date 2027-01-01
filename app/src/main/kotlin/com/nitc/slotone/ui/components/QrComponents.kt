package com.nitc.slotone.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nitc.slotone.ui.theme.SlotOneColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keep the QR code on white in both themes, with a four-module quiet zone.
 */
@Composable
fun MinimalQrCode(
    payload: String,
    modifier: Modifier = Modifier,
    foreground: Color = Color(0xFF0F172A),
    accent: Color = Color(0xFF2563EB),
) {
    val margin = 4
    val matrix = remember(payload) {
        runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to margin,
            )
            QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(26.dp))
            .background(SlotOneColors.SurfaceSubtle)
            .border(1.dp, SlotOneColors.HairlineStrong, RoundedCornerShape(26.dp))
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (matrix != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cols = matrix.width
                    val rows = matrix.height
                    // Gaps between modules break the continuous bars of the finder patterns.
                    val cell = minOf(size.width / cols, size.height / rows).toInt().coerceAtLeast(1)
                    val left = (size.width.toInt() - cols * cell) / 2
                    val top = (size.height.toInt() - rows * cell) / 2
                    val module = Size(cell.toFloat(), cell.toFloat())

                    for (y in 0 until rows) {
                        for (x in 0 until cols) {
                            if (matrix.get(x, y)) {
                                val isTopLeftFinder = x < margin + 7 && y < margin + 7
                                drawRect(
                                    color = if (isTopLeftFinder) accent else foreground,
                                    topLeft = Offset((left + x * cell).toFloat(), (top + y * cell).toFloat()),
                                    size = module,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fullscreen native CameraX + ML Kit live QR scanner with darkened scrim cutout,
 * animated sweeping laser beam, lock-on corner brackets, torch toggle, and clipboard paste fallback.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun LiveQrScannerDialog(
    onScanned: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchOn by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var lockedOn by remember { mutableStateOf(false) }
    var pasteFeedback by remember { mutableStateOf<String?>(null) }
    val handledOnce = remember { AtomicBoolean(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted },
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(pasteFeedback) {
        if (pasteFeedback != null) {
            delay(2600L)
            pasteFeedback = null
        }
    }

    val bracketInset by animateDpAsState(
        targetValue = if (lockedOn) 8.dp else 0.dp,
        animationSpec = SlotOneMotion.SelectDp,
        label = "scannerLockInset",
    )
    val bracketColor by animateColorAsState(
        targetValue = if (lockedOn) Color(0xFF34D399) else Color.White,
        label = "scannerLockColor",
    )

    val scanTransition = rememberInfiniteTransition(label = "qrLaser")
    val laserPhase by scanTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "qrLaserY",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050811)),
        ) {
            if (hasCameraPermission) {
                val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                val barcodeScanner = remember {
                    BarcodeScanning.getClient(
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                            .build(),
                    )
                }

                DisposableEffect(Unit) {
                    onDispose {
                        barcodeScanner.close()
                        analysisExecutor.shutdown()
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener(
                            {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analyzer = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { analysis ->
                                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                            val mediaImage = imageProxy.image
                                            if (mediaImage != null && !handledOnce.get()) {
                                                val input = InputImage.fromMediaImage(
                                                    mediaImage,
                                                    imageProxy.imageInfo.rotationDegrees,
                                                )
                                                barcodeScanner.process(input)
                                                    .addOnSuccessListener { barcodes ->
                                                        val hit = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                                        if (hit != null && handledOnce.compareAndSet(false, true)) {
                                                            previewView.post {
                                                                lockedOn = true
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                scope.launch {
                                                                    delay(160L)
                                                                    onScanned(hit)
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .addOnCompleteListener {
                                                        imageProxy.close()
                                                    }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                    }

                                runCatching {
                                    provider.unbindAll()
                                    val cam = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analyzer,
                                    )
                                    cameraRef = cam
                                }
                            },
                            ContextCompat.getMainExecutor(ctx),
                        )
                        previewView
                    },
                )

                // Darkened Outer Scrim with Cutout + Glowing Corner Brackets + Laser Scan Beam
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val frameSize = 256.dp.toPx()
                    val left = (size.width - frameSize) / 2f
                    val top = (size.height - frameSize) / 2f
                    val cornerR = 28.dp.toPx()

                    // Scrim outside the rounded viewfinder cutout using EvenOdd path
                    val scrimPath = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(0f, 0f, size.width, size.height))
                        addRoundRect(
                            RoundRect(
                                left = left,
                                top = top,
                                right = left + frameSize,
                                bottom = top + frameSize,
                                cornerRadius = CornerRadius(cornerR, cornerR),
                            ),
                        )
                    }
                    drawPath(path = scrimPath, color = Color(0xA6050811))

                    // Subtle glass hairline around cutout
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(left, top),
                        size = Size(frameSize, frameSize),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Animated vertical sweeping laser beam (hidden once locked on)
                    if (!lockedOn) {
                        val beamY = top + frameSize * laserPhase
                        val beamPad = 18.dp.toPx()
                        val glowH = 26.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF60A5FA).copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                startY = beamY - glowH / 2f,
                                endY = beamY + glowH / 2f,
                            ),
                            topLeft = Offset(left + beamPad, beamY - glowH / 2f),
                            size = Size(frameSize - beamPad * 2f, glowH),
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF93C5FD),
                                    Color.White,
                                    Color(0xFF93C5FD),
                                    Color.Transparent,
                                ),
                                startX = left + beamPad,
                                endX = left + frameSize - beamPad,
                            ),
                            start = Offset(left + beamPad, beamY),
                            end = Offset(left + frameSize - beamPad, beamY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Four crisp 28dp rounded corner brackets that pull inward on lock-on
                    val inset = bracketInset.toPx()
                    val bl = left + inset
                    val bt = top + inset
                    val br = left + frameSize - inset
                    val bb = top + frameSize - inset
                    val arm = 28.dp.toPx()
                    val bRadius = 22.dp.toPx()
                    val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

                    // Top-left bracket
                    drawPath(
                        path = Path().apply {
                            moveTo(bl, bt + arm)
                            lineTo(bl, bt + bRadius)
                            quadraticTo(bl, bt, bl + bRadius, bt)
                            lineTo(bl + arm, bt)
                        },
                        color = bracketColor,
                        style = stroke,
                    )
                    // Top-right bracket
                    drawPath(
                        path = Path().apply {
                            moveTo(br - arm, bt)
                            lineTo(br - bRadius, bt)
                            quadraticTo(br, bt, br, bt + bRadius)
                            lineTo(br, bt + arm)
                        },
                        color = bracketColor,
                        style = stroke,
                    )
                    // Bottom-left bracket
                    drawPath(
                        path = Path().apply {
                            moveTo(bl, bb - arm)
                            lineTo(bl, bb - bRadius)
                            quadraticTo(bl, bb, bl + bRadius, bb)
                            lineTo(bl + arm, bb)
                        },
                        color = bracketColor,
                        style = stroke,
                    )
                    // Bottom-right bracket
                    drawPath(
                        path = Path().apply {
                            moveTo(br - arm, bb)
                            lineTo(br - bRadius, bb)
                            quadraticTo(br, bb, br, bb - bRadius)
                            lineTo(br, bb - arm)
                        },
                        color = bracketColor,
                        style = stroke,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        text = "Camera access needed to scan friend QR codes",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        modifier = Modifier.bounceClick(haptic = true, onClick = { permLauncher.launch(Manifest.permission.CAMERA) }),
                        shape = CircleShape,
                        color = SlotOneColors.AccentButton,
                    ) {
                        Text(
                            text = "Grant Camera Permission",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.OnAccent,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                        )
                    }
                }
            }

            // Top Bar Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .bounceClick(haptic = true, onClick = onDismiss),
                    shape = CircleShape,
                    color = Color(0x88080C14),
                    border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.20f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, "Close scanner", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Scan Friend QR",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = if (lockedOn) "Code detected" else "SlotOne Live or Offline QR",
                        fontSize = 11.sp,
                        color = if (lockedOn) Color(0xFF34D399) else Color.White.copy(alpha = 0.72f),
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .bounceClick(haptic = true, onClick = {
                            torchOn = !torchOn
                            cameraRef?.cameraControl?.enableTorch(torchOn)
                        }),
                    shape = CircleShape,
                    color = if (torchOn) SlotOneColors.AccentButton else Color(0x88080C14),
                    border = BorderStroke(
                        0.85.dp,
                        if (torchOn) Color.Transparent else Color.White.copy(alpha = 0.20f),
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Toggle flash",
                            tint = if (torchOn) SlotOneColors.OnAccent else Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Bottom Hint + Inline Clipboard Feedback + Paste Code Fallback
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = pasteFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC351620),
                        border = BorderStroke(0.85.dp, Color(0xFFFB7185).copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = pasteFeedback.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFECDD3),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }

                Text(
                    text = "Point at a friend's SlotOne QR code to add their timetable instantly",
                    fontSize = 12.5.sp,
                    color = Color.White.copy(alpha = 0.84f),
                    textAlign = TextAlign.Center,
                )

                Surface(
                    modifier = Modifier.bounceClick(haptic = true, onClick = {
                        val text = clipboard.getText()?.text?.trim().orEmpty()
                        if (text.isNotBlank()) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onScanned(text)
                        } else {
                            pasteFeedback = "Clipboard is empty — copy a share code first"
                        }
                    }),
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.28f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Paste Share Code",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
