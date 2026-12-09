package com.zacky.docar.kamera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zacky.docar.sensor.Kesiapan
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.delay

private val SELECTOR_4_3 = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .build()

class KameraController {
    internal var ambil: (() -> Unit)? = null

    fun capture() {
        ambil?.invoke()
    }
}

@Composable
fun rememberKameraController(): KameraController = remember { KameraController() }

@Composable
fun KameraPreview(
    controller: KameraController,
    siap: Boolean,
    lux: Float?,
    senter: Boolean?,
    modeBuku: Boolean = false,
    sisiBuku: Int = 2,
    onFoto: (File, List<com.zacky.docar.gambar.Titik>?) -> Unit,
    onSegi: (SegiLayar?) -> Unit,
    onCahaya: (terang: Float, bayangan: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(SELECTOR_4_3)
            .build()
    }
    // Preview dan analyzer wajib punya rasio sama; kalau beda, pemetaan quad ke
    // layar meleset karena PreviewView memakai FIT_CENTER.
    val imageAnalysis = remember {
        ImageAnalysis.Builder()
            .setResolutionSelector(SELECTOR_4_3)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }
    val eksekutor = remember { Executors.newSingleThreadExecutor() }
    val utama = remember { ContextCompat.getMainExecutor(context) }
    val onSegiKini by rememberUpdatedState(onSegi)
    val onCahayaKini by rememberUpdatedState(onCahaya)

    var segTerakhir by remember { mutableStateOf<List<com.zacky.docar.gambar.Titik>?>(null) }

    // Analis harus hidup selama sesi kamera. Kalau dibuat per frame, riwayat quad
    // (smoothing + penahan flicker) ikut ter-reset tiap frame dan tidak pernah aktif.
    val analis = remember {
        AnalisDokumen(
            onSegi = { segi ->
                segTerakhir = segi?.titik?.takeIf { it.size == 4 }
                utama.execute { onSegiKini(segi) }
            },
            onCahaya = { terang, bayangan ->
                utama.execute { onCahayaKini(terang, bayangan) }
            },
            modeBuku = modeBuku,
            sisiBuku = sisiBuku,
        )
    }
    LaunchedEffect(modeBuku, sisiBuku) {
        analis.modeBuku = modeBuku
        analis.sisiBuku = sisiBuku
    }

    DisposableEffect(Unit) {
        imageAnalysis.setAnalyzer(eksekutor) { image -> analis.analyze(image) }
        onDispose { eksekutor.shutdown() }
    }

    var kamera by remember { mutableStateOf<Camera?>(null) }
    var sedangAmbil by remember { mutableStateOf(false) }

    fun potret() {
        if (sedangAmbil) return
        sedangAmbil = true
        val file = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        val quadSaat = segTerakhir
        val opsi = ImageCapture.OutputFileOptions.Builder(file).build()
        imageCapture.takePicture(
            opsi,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    sedangAmbil = false
                    onFoto(file, quadSaat)
                }

                override fun onError(exception: ImageCaptureException) {
                    sedangAmbil = false
                }
            },
        )
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null

        future.addListener(
            {
                provider = future.get()
                val preview = Preview.Builder()
                    .setResolutionSelector(SELECTOR_4_3)
                    .build()
                    .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                provider?.unbindAll()
                kamera = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    imageAnalysis,
                )
            },
            ContextCompat.getMainExecutor(context),
        )

        onDispose {
            provider?.unbindAll()
            kamera = null
        }
    }

    // senter null = otomatis mengikuti sensor cahaya.
    val senterNyala = senter ?: (lux != null && lux < Kesiapan.LUX_MIN)

    LaunchedEffect(kamera, senterNyala) {
        runCatching {
            kamera?.cameraControl?.enableTorch(senterNyala)
        }
    }

    // Jeda pendek setelah cincin penuh; durasi tahan sudah dihitung MesinCapture.
    LaunchedEffect(siap) {
        if (siap) {
            delay(150)
            potret()
        }
    }

    SideEffect { controller.ambil = ::potret }

    AndroidView(factory = { previewView }, modifier = modifier)
}
