package com.airoad.detector

import android.graphics.Paint
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlin.math.max

/** Camera preview (centre-cropped) with the detection overlay drawn on top. Binds while on screen. */
@Composable
fun CameraView(model: AppModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(model.front, owner) {
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            try {
                val provider = future.get()
                val preview = Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).build()
                    .also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build().also { it.setAnalyzer(model.analysisExecutor, model.pipeline) }
                val selector = if (model.front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(owner, selector, preview, analysis)
            } catch (e: Exception) {
                model.result = FrameResult(status = "Camera error: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { future.get().unbindAll() } }
    }

    Box(modifier.clipToBounds()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        DetectionOverlay(model.result, model.dim)
    }
}

@Composable
fun DetectionOverlay(result: FrameResult, dim: Boolean) {
    val text = remember {
        Paint().apply { textSize = 30f; isAntiAlias = true; color = android.graphics.Color.WHITE }
    }
    val bg = remember { Paint().apply { style = Paint.Style.FILL } }
    Canvas(Modifier.fillMaxSize()) {
        if (result.frameW <= 0 || result.frameH <= 0) return@Canvas
        // Same centre-crop mapping as PreviewView.FILL_CENTER
        val scale = max(size.width / result.frameW, size.height / result.frameH)
        val dx = (size.width - result.frameW * scale) / 2f
        val dy = (size.height - result.frameH * scale) / 2f
        val alpha = if (dim) 120 else 255
        for (t in result.tracks) {
            val argb = (classColor(t.label) and 0x00FFFFFF) or (alpha shl 24)
            val l = t.box.left * scale + dx
            val tp = t.box.top * scale + dy
            drawRect(Color(argb), Offset(l, tp), Size(t.box.width() * scale, t.box.height() * scale), style = Stroke(width = 4f))
            val d = estimateDistanceM(t.label, t.box.height(), result.frameW, result.frameH)
            val label = "#${t.id} ${t.label} ${(t.score * 100).toInt()}%" + (d?.let { " ~${it.toInt()}m est." } ?: "")
            val tw = text.measureText(label)
            bg.color = argb
            text.alpha = alpha
            drawContext.canvas.nativeCanvas.apply {
                drawRect(l, tp - 38f, l + tw + 12f, tp, bg)
                drawText(label, l + 6f, tp - 9f, text)
            }
        }
    }
}
