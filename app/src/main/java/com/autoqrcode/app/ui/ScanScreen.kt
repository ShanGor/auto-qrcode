package com.autoqrcode.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.ViewGroup
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autoqrcode.app.ScanViewModel
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ScanScreen(viewModel: ScanViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var hasCameraPermission by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Auto QR Decode",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.fillMaxWidth()
        )
        StatusCard(
            partsCaptured = state.partsCaptured,
            duplicates = state.duplicates,
            lastMessage = state.lastMessage,
            outputPath = state.outputPath,
            lastPartIndex = state.lastPartIndex
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { viewModel.setScanningEnabled(!state.isScanning) },
                modifier = Modifier.weight(1f)
            ) { Text(if (state.isScanning) "Stop" else "Start") }

            Button(
                onClick = viewModel::clearAll,
                modifier = Modifier.weight(1f)
            ) { Text("Clear files") }

            Button(
                onClick = { openFolder(context = context, path = state.outputPath) },
                modifier = Modifier.weight(1f)
            ) { Text("Open folder") }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            var delayText by remember(state.delayMillis) {
                mutableStateOf(String.format(Locale.ROOT, "%.2f", state.delayMillis / 1000.0))
            }
            TextField(
                value = delayText,
                onValueChange = {
                    delayText = it
                    it.toDoubleOrNull()?.let { seconds ->
                        viewModel.updateDelayMillis((seconds * 1000).toLong())
                    }
                },
                modifier = Modifier.weight(1f),
                label = { Text("Delay seconds after success") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Text(
                text = if (state.isPausedForDelay) "Pausing…" else "Ready",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 4.dp)
            )
        }

        if (hasCameraPermission) {
            // 修改开始：使用 Box 包裹并强制裁剪
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .requiredHeight(400.dp) // 1. 在这里固定高度
                    .clipToBounds()         // 2. 关键：强制裁剪超出部分，防止 PreviewView 溢出
                    .background(Color.Black) // 可选：避免加载时的白屏闪烁
            ) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(), // 3. 让 CameraPreview 填满这个 Box 即可
                    onDecoded = viewModel::handleRawPayload,
                    isActive = state.isScanning
                )
            }
        } else {
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant camera permission")
            }
        }

        Text(
            text = "Tip: keep the phone steady; the app will ignore repeated frames.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LaunchedEffect(state.showSuccessPopup) {
            if (state.showSuccessPopup) {
                snackbarHostState.showSnackbar(
                    message = "Captured part ${state.lastPartIndex} ✅",
                    withDismissAction = false,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
}

@Composable
private fun StatusCard(
    partsCaptured: Int,
    duplicates: Int,
    lastMessage: String,
    outputPath: String,
    lastPartIndex: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Captured parts: $partsCaptured", style = MaterialTheme.typography.bodyLarge)
            Text("Last part index: $lastPartIndex", style = MaterialTheme.typography.bodyMedium)
            Text("Duplicates ignored: $duplicates", style = MaterialTheme.typography.bodyMedium)
            if (lastMessage.isNotBlank()) {
                Text("Last: $lastMessage", style = MaterialTheme.typography.bodyMedium)
            }
            Text("Output: $outputPath", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier = Modifier,
    onDecoded: (String) -> Unit,
    isActive: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val previewExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            previewExecutor.shutdown()
            cameraProviderFuture.get().unbindAll()
        }
    }

    if (!isActive) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(Color.Black)
            }
            Text(text = "Stopped", color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
        DisposableEffect(Unit) {
            onDispose { cameraProviderFuture.get().unbindAll() }
        }
        return
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            val previewView = PreviewView(viewContext).apply {
                implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scanner = BarcodeScanning.getClient(options)

            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(
                    AspectRatioStrategy(
                        AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY.preferredAspectRatio,
                        AspectRatioStrategy.FALLBACK_RULE_AUTO
                    )
                )
                .build()

            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
                .apply {
                    setAnalyzer(
                        previewExecutor,
                        BarcodeAnalyzer(
                            scanner = scanner,
                            onDecoded = onDecoded
                        )
                    )
                }

            cameraProviderFuture.addListener(
                {
                    runCatching {
                        val cameraProvider = cameraProviderFuture.get()
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    }
                },
                ContextCompat.getMainExecutor(viewContext)
            )

            previewView
        }
    )
}

@RequiresApi(Build.VERSION_CODES.O)
private fun openFolder(context: Context, path: String) {
    val file = File(path)
    // 确保我们要打开的是文件夹，如果是文件则取其父目录
    val dir = if (file.isFile) file.parentFile else file
    if (dir == null) return

    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)

    val extRoot = Environment.getExternalStorageDirectory().absolutePath
    // 检查路径是否在外部存储中
    if (dir.absolutePath.startsWith(extRoot)) {
        // 获取相对路径，例如 "Documents/MyQR"
        // 注意：removePrefix 可能会留下一个开头的 "/"，需要去掉
        val relative = dir.absolutePath.removePrefix(extRoot).trim('/')

        // 构建 Document ID，格式通常是 "primary:Documents/MyQR"
        val docId = "primary:$relative"

        // 【关键修改】：使用 buildDocumentUri 而不是 buildTreeDocumentUri
        // EXTRA_INITIAL_URI 期望指向目标文件夹的 Document URI
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)

        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri)
    }

    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    runCatching {
        context.startActivity(intent)
    }.onFailure {
        // 如果跳转失败（比如设备不支持 DocumentsUI），可以在这里处理
        it.printStackTrace()
    }
}

private class BarcodeAnalyzer(
    private val scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    private val onDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {
    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        val mediaImage = image.image ?: run {
            image.close(); return
        }
        val inputImage = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                barcodes.firstOrNull { it.rawValue != null }?.rawValue?.let(onDecoded)
            }
            .addOnCompleteListener { image.close() }
    }
}
