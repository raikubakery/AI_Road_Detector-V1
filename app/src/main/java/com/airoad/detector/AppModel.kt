package com.airoad.detector

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

/** Single shared state holder for all tabs. */
class AppModel(private val ctx: Context) {
    val store = Store(ctx)
    val gps = GpsTracker(ctx)
    val anpr = Anpr(store)
    val video = VideoAnalyzer(ctx)

    val models: List<String> = (ctx.assets.list("") ?: emptyArray()).filter { it.endsWith(".onnx") }.sorted()

    var selected by mutableStateOf(models.firstOrNull { it.startsWith("yolo11") } ?: models.firstOrNull() ?: "")
    var conf by mutableFloatStateOf(0.35f)
    var iou by mutableFloatStateOf(0.5f)
    var nnapi by mutableStateOf(false)
    var running by mutableStateOf(true)
    var front by mutableStateOf(false)
    var dim by mutableStateOf(false)
    var themeMode by mutableIntStateOf(0)
    var scanningPlates by mutableStateOf(false)
    var result by mutableStateOf(FrameResult())

    val analysisExecutor = Executors.newSingleThreadExecutor()
    val pipeline = Pipeline(
        ctx, store, gps, anpr,
        onResult = { result = it },
        onMessage = { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
    )

    fun applySettings() {
        pipeline.conf = conf
        pipeline.iouThreshold = iou
        pipeline.paused = !running
        anpr.enabled = scanningPlates
    }

    fun reload() {
        if (selected.isNotEmpty()) pipeline.load(selected, nnapi)
    }

    fun shutdown() {
        gps.stop()
        pipeline.shutdown()
        analysisExecutor.shutdown()
    }
}
