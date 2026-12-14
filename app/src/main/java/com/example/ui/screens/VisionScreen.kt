package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.ToolResultUiState
import com.example.model.VisionMode
import com.example.system.DeviceActionExecutor
import com.example.ui.components.AegisGlassCard
import com.example.ui.components.AegisMarkdownText
import com.example.ui.theme.AegisTheme
import java.util.concurrent.Executors

@Composable
fun VisionScreen(
    language: AegisLanguage,
    capturedBitmap: Bitmap?,
    selectedMode: VisionMode,
    resultState: ToolResultUiState,
    onBack: () -> Unit,
    onSelectMode: (VisionMode) -> Unit,
    onSetCapturedBitmap: (Bitmap?) -> Unit,
    onPickGalleryImage: () -> Unit,
    onAnalyze: (Bitmap, String) -> Unit,
    onSpeakResult: (String) -> Unit,
    onContinueInChat: (Bitmap, String, String) -> Unit,
    onNotify: (String) -> Unit,
    accessibilityConnected: Boolean = false,
    onPickVideo: () -> Unit = {},
    onPickPdfVisual: () -> Unit = {},
    onCaptureActiveScreen: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extended = AegisTheme.extended

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onNotify(AegisCopy.t(language, "ক্যামেরা অনুমতি ছাড়া গ্যালারি থেকে ছবি বিশ্লেষণ করতে পারবেন।", "Camera denied — you can still pick images from gallery."))
        }
    }

    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var torchEnabled by rememberSaveable { mutableStateOf(false) }
    var customPrompt by rememberSaveable { mutableStateOf("") }
    var capturingFrame by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val captureDecodeExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            captureDecodeExecutor.shutdown()
        }
    }

    val effectivePrompt = customPrompt.trim().ifEmpty { AegisCopy.visionDefaultPrompt(language, selectedMode) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = "OPTICAL INTELLIGENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AegisCopy.t(language, "ক্যামেরা ভিশন ও স্ক্যানার", "Camera Vision"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Live CameraX preview or captured frame preview
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = extended.deepHull,
                border = BorderStroke(1.dp, extended.cyanHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (capturedBitmap != null) {
                        Image(
                            bitmap = capturedBitmap.asImageBitmap(),
                            contentDescription = AegisCopy.t(language, "নির্বাচিত ছবি", "Selected image"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        FilledTonalButton(
                            onClick = { onSetCapturedBitmap(null) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .testTag("vision_retake_btn"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "নতুন ছবি", "Retake"))
                        }
                    } else if (!hasCameraPermission) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "লাইভ ক্যামেরা প্রিভিউর জন্য ক্যামেরা অনুমতি দিন অথবা গ্যালারি থেকে ছবি বাছুন।",
                                    "Grant camera permission for live scanning, or pick an image from your gallery.",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.testTag("vision_grant_camera_btn"),
                                ) {
                                    Text(AegisCopy.t(language, "ক্যামেরা চালু", "Allow Camera"))
                                }
                                OutlinedButton(
                                    onClick = onPickGalleryImage,
                                    modifier = Modifier.testTag("vision_gallery_fallback_btn"),
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(AegisCopy.t(language, "গ্যালারি", "Gallery"))
                                }
                            }
                        }
                    } else if (cameraError != null) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = cameraError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.gold,
                            )
                            OutlinedButton(onClick = onPickGalleryImage) {
                                Text(AegisCopy.t(language, "গ্যালারি থেকে নিন", "Pick from Gallery"))
                            }
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }
                            },
                            update = { previewView ->
                                val future = ProcessCameraProvider.getInstance(context)
                                future.addListener(
                                    {
                                        runCatching {
                                            val provider = future.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val capture = ImageCapture.Builder()
                                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                                .build()
                                            val selector = if (useFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }
                                            provider.unbindAll()
                                            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                                            boundCamera = camera
                                            imageCapture = capture
                                            cameraError = null
                                            if (!useFrontCamera && camera.cameraInfo.hasFlashUnit()) {
                                                camera.cameraControl.enableTorch(torchEnabled)
                                            }
                                        }.onFailure { err ->
                                            cameraError = err.localizedMessage
                                                ?: AegisCopy.t(language, "ক্যামেরা শুরু করা যায়নি।", "Could not start camera.")
                                        }
                                    },
                                    ContextCompat.getMainExecutor(context),
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp)),
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!useFrontCamera && boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                                FilledTonalIconButton(
                                    onClick = {
                                        val next = !torchEnabled
                                        torchEnabled = next
                                        boundCamera?.cameraControl?.enableTorch(next)
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                        contentDescription = AegisCopy.t(language, "ফ্ল্যাশ", "Toggle flash"),
                                        tint = if (torchEnabled) extended.goldBright else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    torchEnabled = false
                                    useFrontCamera = !useFrontCamera
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("vision_flip_camera_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cameraswitch,
                                    contentDescription = AegisCopy.t(language, "ক্যামেরা পরিবর্তন", "Switch camera"),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(
                                onClick = onPickGalleryImage,
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("vision_gallery_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = AegisCopy.t(language, "গ্যালারি", "Pick image"),
                                )
                            }
                            Surface(
                                onClick = {
                                    val capture = imageCapture ?: return@Surface
                                    if (capturingFrame) return@Surface
                                    val promptForCapture = effectivePrompt
                                    val mainExecutor = ContextCompat.getMainExecutor(context)
                                    capturingFrame = true
                                    capture.takePicture(
                                        captureDecodeExecutor,
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = try {
                                                    imageProxyToBitmap(image, maxDim = 1440)
                                                } finally {
                                                    image.close()
                                                }
                                                mainExecutor.execute {
                                                    capturingFrame = false
                                                    if (bmp != null) {
                                                        onSetCapturedBitmap(bmp)
                                                        onAnalyze(bmp, promptForCapture)
                                                    } else {
                                                        onNotify(AegisCopy.t(language, "ছবি প্রসেস করা যায়নি।", "Could not decode captured frame."))
                                                    }
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                mainExecutor.execute {
                                                    capturingFrame = false
                                                    onNotify(
                                                        exception.localizedMessage
                                                            ?: AegisCopy.t(language, "ছবি তোলা যায়নি।", "Capture failed."),
                                                    )
                                                }
                                            }
                                        },
                                    )
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(3.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("vision_capture_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (capturingFrame) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = AegisCopy.t(language, "স্ক্যান করুন", "Capture and analyze"),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Multimodal source actions: Video, Visual PDF, Active Screen
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilledTonalButton(
                        onClick = onPickVideo,
                        modifier = Modifier.testTag("vision_pick_video_btn"),
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AegisCopy.t(language, "ভিডিও বিশ্লেষণ", "Video Analysis"))
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onPickPdfVisual,
                        modifier = Modifier.testTag("vision_pick_pdf_btn"),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AegisCopy.t(language, "ভিজ্যুয়াল PDF", "Visual PDF"))
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onCaptureActiveScreen,
                        modifier = Modifier.testTag("vision_capture_screen_btn"),
                    ) {
                        Icon(Icons.Filled.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (accessibilityConnected) {
                                AegisCopy.t(language, "স্ক্রিন পড়ুন (সক্রিয়)", "Read Screen (Live)")
                            } else {
                                AegisCopy.t(language, "স্ক্রিন বিশ্লেষণ", "Read Screen")
                            },
                        )
                    }
                }
            }

            // Vision mode selector chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VisionMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(AegisCopy.visionModeLabel(language, mode)) },
                        modifier = Modifier.testTag("vision_mode_${mode.wire}"),
                    )
                }
            }

            OutlinedTextField(
                value = customPrompt,
                onValueChange = { if (it.length <= 400) customPrompt = it },
                placeholder = {
                    Text(AegisCopy.t(language, "কাস্টম প্রশ্ন (ঐচ্ছিক)…", "Optional question about the image…"))
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vision_prompt_input"),
            )

            if (capturedBitmap != null) {
                Button(
                    onClick = { onAnalyze(capturedBitmap, effectivePrompt) },
                    enabled = resultState !is ToolResultUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vision_analyze_btn"),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(AegisCopy.t(language, "Gemini দিয়ে বিশ্লেষণ করুন", "Analyze with Gemini"))
                }
            }

            // Streaming analysis result
            when (resultState) {
                ToolResultUiState.Idle -> Unit
                ToolResultUiState.Loading -> {
                    AegisGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(AegisCopy.t(language, "এজিস ছবিটি বিশ্লেষণ করছে…", "Aegis is analyzing the image…"))
                        }
                    }
                }
                is ToolResultUiState.Error -> {
                    AegisGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentBorder = extended.crimson.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = resultState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.crimson,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                is ToolResultUiState.Streaming,
                is ToolResultUiState.Success -> {
                    val isStreaming = resultState is ToolResultUiState.Streaming
                    val outputText = if (resultState is ToolResultUiState.Streaming) {
                        resultState.text
                    } else {
                        (resultState as ToolResultUiState.Success).text
                    }
                    AegisGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vision_result_card"),
                        accentBorder = extended.cyanHairline,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (isStreaming) {
                                    AegisCopy.t(language, "বিশ্লেষণ চলছে…", "ANALYZING…")
                                } else {
                                    AegisCopy.t(language, "ভিশন রিপোর্ট", "VISION REPORT")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AegisMarkdownText(
                                text = outputText,
                                showCursor = isStreaming,
                            )
                            if (!isStreaming && outputText.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                DeviceActionExecutor.copyToClipboard(context, outputText, "Aegis Vision")
                                                onNotify(AegisCopy.t(language, "কপি করা হয়েছে।", "Copied to clipboard."))
                                            },
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = AegisCopy.t(language, "কপি", "Copy"))
                                        }
                                        IconButton(onClick = { DeviceActionExecutor.shareText(context, outputText) }) {
                                            Icon(Icons.Filled.Share, contentDescription = AegisCopy.t(language, "শেয়ার", "Share"))
                                        }
                                        IconButton(onClick = { onSpeakResult(outputText) }) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = AegisCopy.t(language, "শুনুন", "Read aloud"))
                                        }
                                    }
                                    if (capturedBitmap != null) {
                                        FilledTonalButton(
                                            onClick = { onContinueInChat(capturedBitmap, effectivePrompt, outputText) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(AegisCopy.t(language, "চ্যাটে চালান", "Open in Chat"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun imageProxyToBitmap(proxy: ImageProxy, maxDim: Int = 1440): Bitmap? = runCatching {
    val buffer = proxy.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    var largest = maxOf(bounds.outWidth, bounds.outHeight)
    while (largest > maxDim) {
        sample *= 2
        largest /= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
    val rotation = proxy.imageInfo.rotationDegrees
    if (rotation == 0) {
        raw
    } else {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) {
            raw.recycle()
        }
        rotated
    }
}.getOrNull()
