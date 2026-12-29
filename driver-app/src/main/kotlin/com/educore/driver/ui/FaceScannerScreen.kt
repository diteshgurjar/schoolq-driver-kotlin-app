package com.educore.driver.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.educore.ui.theme.EduColors
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/**
 * Full-screen non-scrollable CameraX + ML Kit Face Verification Screen.
 * Captures an actual live JPEG selfie when ML Kit detects a centered face and submits
 * those bytes to PHP server verification (`verify_driver_face` / `verify_student_face`).
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun FaceScannerScreen(
    title: String,
    subtitle: String,
    subjectName: String,
    subjectPhotoUrl: String = "",
    defaultFrontCamera: Boolean = true,
    isServerVerifying: Boolean = false,
    serverError: String? = null,
    onCaptureAndVerify: (jpegBytes: ByteArray) -> Unit,
    onClearError: () -> Unit = {},
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val hasHardwareCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            camPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var useFrontCamera by remember { mutableStateOf(defaultFrontCamera) }
    var faceDetected by remember { mutableStateOf(false) }
    var stableFrames by remember { mutableIntStateOf(0) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var submittedForVerify by remember { mutableStateOf(false) }
    var localNotice by remember { mutableStateOf<String?>(null) }

    val frameLock = remember { Any() }
    var latestCapturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isDisposed by remember { mutableStateOf(false) }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = scanProgress,
        animationSpec = tween(durationMillis = 200),
        label = "faceProgress"
    )

    val detector = remember {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .enableTracking()
            .build()
        FaceDetection.getClient(opts)
    }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            isDisposed = true
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            runCatching { detector.close() }
            runCatching { analyzerExecutor.shutdown() }
            synchronized(frameLock) {
                latestCapturedBitmap?.recycle()
                latestCapturedBitmap = null
            }
        }
    }

    // Bind CameraX ONLY when camera permission, hardware presence, or lens flips (NEVER inside AndroidView.update!)
    LaunchedEffect(hasCameraPerm, hasHardwareCamera, useFrontCamera) {
        if (!hasCameraPerm || !hasHardwareCamera) return@LaunchedEffect
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            if (isDisposed) return@addListener
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage != null && !submittedForVerify && !isServerVerifying && !isDisposed) {
                    val rot = imageProxy.imageInfo.rotationDegrees
                    val input = InputImage.fromMediaImage(mediaImage, rot)
                    detector.process(input)
                        .addOnSuccessListener { faces ->
                            val validFace = faces.firstOrNull {
                                it.boundingBox.width() > 45 && it.boundingBox.height() > 45
                            }
                            if (validFace != null) {
                                val box = validFace.boundingBox
                                val faceCrop = runCatching {
                                    val rawBmp = imageProxy.toBitmap()
                                    val upright = rotateBitmapNoMirror(rawBmp, rot.toFloat())
                                    cropFaceWithMargin(upright, box, maxSide = 224)
                                }.getOrNull()
                                if (faceCrop != null) {
                                    synchronized(frameLock) {
                                        if (!isDisposed) {
                                            latestCapturedBitmap = faceCrop
                                        }
                                    }
                                    mainExecutor.execute {
                                        if (!isDisposed) {
                                            faceDetected = true
                                            localNotice = null
                                            stableFrames = (stableFrames + 1).coerceAtMost(2)
                                            scanProgress = (stableFrames / 2f).coerceIn(0.5f, 1f)
                                        }
                                    }
                                }
                            } else {
                                mainExecutor.execute {
                                    if (!isDisposed) {
                                        faceDetected = false
                                        stableFrames = (stableFrames - 1).coerceAtLeast(0)
                                        scanProgress = (stableFrames / 2f).coerceIn(0f, 1f)
                                    }
                                }
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                } else {
                    imageProxy.close()
                }
            }
            val selector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            runCatching {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            }.onFailure {
                runCatching {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }
            }
        }, mainExecutor)
    }

    fun triggerCaptureSubmission() {
        if (submittedForVerify || isServerVerifying) return
        val jpeg = synchronized(frameLock) {
            latestCapturedBitmap?.let { encodeBitmapToJpeg(it) }
        }
        if (jpeg == null || jpeg.isEmpty()) {
            localNotice = "Capturing camera frame... keep face steady for 1 second."
            return
        }
        localNotice = null
        submittedForVerify = true
        scanProgress = 1f
        onCaptureAndVerify(jpeg)
    }

    // Automatically submit live capture once 2 stable face frames are seen (unless showing an error waiting for Retry)
    LaunchedEffect(stableFrames, serverError, isServerVerifying, submittedForVerify) {
        if (stableFrames >= 2 && !submittedForVerify && !isServerVerifying && serverError.isNullOrBlank()) {
            triggerCaptureSubmission()
        }
    }

    fun retryScan() {
        onClearError()
        localNotice = null
        submittedForVerify = false
        stableFrames = 0
        scanProgress = 0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EduColors.DriverNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Cancel", tint = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1)
                    Text(subtitle, color = Color(0xFF93C5FD), fontSize = 12.sp, maxLines = 1)
                }

                IconButton(
                    onClick = {
                        useFrontCamera = !useFrontCamera
                        retryScan()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.Outlined.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                }
            }

            // Subject Identity Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RemoteAvatar(
                        url = subjectPhotoUrl,
                        fallbackText = subjectName,
                        size = 36.dp,
                        containerColor = EduColors.DriverRoyalBlue,
                        contentColor = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(subjectName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            // Circular Camera Preview + Animated Ring
            Box(
                modifier = Modifier.size(256.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.22f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 14f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = when {
                            !serverError.isNullOrBlank() -> EduColors.Error
                            isServerVerifying -> Color(0xFF22C55E)
                            faceDetected -> Color(0xFF38BDF8)
                            else -> Color(0xFFF59E0B)
                        },
                        startAngle = -90f,
                        sweepAngle = (animatedProgress * 360f).coerceIn(0f, 360f),
                        useCenter = false,
                        style = Stroke(width = 14f, cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(232.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A192F)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!hasCameraPerm) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Outlined.Face, null, tint = Color.White, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Camera permission required for face scan", color = Color.White, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                        }
                    } else if (!hasHardwareCamera) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Outlined.NoPhotography, null, tint = EduColors.Warning, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No camera detected on this device", color = Color.White, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                        }
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { previewView }
                        )
                    }
                }
            }

            // Server Verification Status / Error & Action Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasError = !serverError.isNullOrBlank()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        hasError -> Color(0xFF7F1D1D)
                        isServerVerifying -> Color(0xFF065F46)
                        faceDetected -> Color(0xFF1E3A8A)
                        else -> Color.White.copy(alpha = 0.1f)
                    },
                    border = BorderStroke(1.dp, if (hasError) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isServerVerifying) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                when {
                                    hasError -> Icons.Outlined.ErrorOutline
                                    faceDetected -> Icons.Outlined.CheckCircle
                                    else -> Icons.Outlined.Face
                                },
                                contentDescription = null,
                                tint = when {
                                    hasError -> Color(0xFFFECACA)
                                    faceDetected -> Color(0xFF4ADE80)
                                    else -> Color(0xFF93C5FD)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                !hasCameraPerm -> "Tap button below to grant Camera permission"
                                hasError -> serverError!!
                                !localNotice.isNullOrBlank() -> localNotice!!
                                isServerVerifying -> "Matching face with School ERP server..."
                                faceDetected -> "Face Detected · Verifying (${(animatedProgress * 100).toInt()}%)"
                                else -> "Align your face inside the circle"
                            },
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                when {
                    !hasCameraPerm -> {
                        Button(
                            onClick = { camPermLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                        ) {
                            Text("Allow Camera Permission", fontWeight = FontWeight.Bold)
                        }
                    }
                    hasError -> {
                        Button(
                            onClick = { retryScan() },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Face Scan", fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = { triggerCaptureSubmission() },
                            enabled = faceDetected && !isServerVerifying && !submittedForVerify,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduColors.Success,
                                disabledContainerColor = Color.White.copy(alpha = 0.18f)
                            )
                        ) {
                            Text(
                                text = when {
                                    isServerVerifying -> "Verifying with Backend..."
                                    faceDetected -> "Verify Face & Start Shift"
                                    else -> "Waiting for Clear Face..."
                                },
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun rotateBitmapNoMirror(source: Bitmap, degrees: Float): Bitmap {
    if (degrees == 0f) return source
    val matrix = Matrix()
    matrix.postRotate(degrees)
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun cropFaceWithMargin(source: Bitmap, box: android.graphics.Rect, maxSide: Int = 224): Bitmap {
    val w = source.width
    val h = source.height
    val padX = (box.width() * 0.38f).toInt()
    val padY = (box.height() * 0.38f).toInt()
    val left = (box.left - padX).coerceIn(0, (w - 2).coerceAtLeast(0))
    val top = (box.top - padY).coerceIn(0, (h - 2).coerceAtLeast(0))
    val right = (box.right + padX).coerceIn((left + 2).coerceAtMost(w), w)
    val bottom = (box.bottom + padY).coerceIn((top + 2).coerceAtMost(h), h)
    val cropW = (right - left).coerceAtLeast(1)
    val cropH = (bottom - top).coerceAtLeast(1)
    val cropped = Bitmap.createBitmap(source, left, top, cropW, cropH)
    val scale = minOf(maxSide.toFloat() / cropped.width.coerceAtLeast(1), maxSide.toFloat() / cropped.height.coerceAtLeast(1), 1f)
    return if (scale < 1f) {
        val nw = (cropped.width * scale).toInt().coerceAtLeast(1)
        val nh = (cropped.height * scale).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(cropped, nw, nh, true)
    } else {
        cropped
    }
}

private fun encodeBitmapToJpeg(bitmap: Bitmap): ByteArray? {
    return runCatching {
        val maxSide = 260
        val scale = minOf(maxSide.toFloat() / bitmap.width.coerceAtLeast(1), maxSide.toFloat() / bitmap.height.coerceAtLeast(1), 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
        } else bitmap
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 84, out)
        out.toByteArray()
    }.getOrNull()
}
