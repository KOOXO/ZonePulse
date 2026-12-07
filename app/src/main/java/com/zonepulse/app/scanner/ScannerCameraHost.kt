package com.zonepulse.app.scanner

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

/**
 * Lifecycle-aware CameraX [PreviewView] + throttled [ImageAnalysis] host.
 *
 * - Binds only when [isActive] is true AND host lifecycle is at least STARTED/RESUMED
 * - Immediately unbinds when [isActive] becomes false (tab switch / stop) or on ON_PAUSE
 * - Uses [ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST] with a dedicated single-thread executor
 */
@Composable
internal fun ScannerCameraHost(
    isActive: Boolean,
    onSample: (OcrScanSample) -> Unit,
    onCameraAvailabilityError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnSample by rememberUpdatedState(onSample)
    val currentOnError by rememberUpdatedState(onCameraAvailabilityError)

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            // TextureView avoids SurfaceView Z-order/clipping artifacts inside Compose transitions
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val analysisExecutor = remember {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ZonePulse-OcrAnalysis").apply { isDaemon = true }
        }
    }

    val analyzer = remember {
        CameraAnalyzer { sample -> currentOnSample(sample) }
    }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive || cameraProvider != null) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { provider -> cameraProvider = provider }
                    .onFailure { currentOnError() }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    val shouldBind = isActive && isLifecycleResumed
    DisposableEffect(cameraProvider, shouldBind, lifecycleOwner) {
        val provider = cameraProvider
        if (provider == null) {
            onDispose { }
        } else if (!shouldBind) {
            runCatching { provider.unbindAll() }
            onDispose { }
        } else {
            val bound = runCatching {
                provider.unbindAll()

                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }

                if (selector == null) {
                    currentOnError()
                    false
                } else {
                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .apply {
                            setAnalyzer(analysisExecutor, analyzer)
                        }

                    provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis,
                    )
                    true
                }
            }.getOrElse {
                currentOnError()
                false
            }

            onDispose {
                if (bound) {
                    runCatching { provider.unbindAll() }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProvider?.unbindAll() }
            analyzer.close()
            analysisExecutor.shutdownNow()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}
