package com.airoad.detector

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

data class FrameResult(
    val tracks: List<Track> = emptyList(),
    val frameW: Int = 0,
    val frameH: Int = 0,
    val inferenceMs: Long = 0,
    val fps: Float = 0f,
    val model: String = "",
    val inputSize: Int = 0,
    val provider: String = "",
    val counts: Map<String, Int> = emptyMap(),
    val status: String = "Loading model..."
)

/** Camera frame -> YOLO -> tracker -> (optional) plate OCR / capture -> UI. */
class Pipeline(
    private val context: Context,
    private val store: Store,
    private val gps: GpsTracker,
    private val anpr: Anpr,
    private val onResult: (FrameResult) -> Unit,
    private val onMessage: (String) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile var conf = 0.35f
    @Volatile var iouThreshold = 0.5f
    @Volatile var paused = false
    @Volatile var captureRequested = false

    private val lock = Any()
    private var detector: YoloDetector? = null
    private var modelName = ""
    private var tracker = Tracker()
    private var lastFrameNs = 0L
    private var fps = 0f
    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()

    fun load(asset: String, nnapi: Boolean) {
        post(FrameResult(model = asset, status = "Loading ${prettyModel(asset)}..."))
        loader.execute {
            try {
                val d = YoloDetector(context, asset, nnapi)
                synchronized(lock) {
                    detector?.close()
                    detector = d
                    modelName = asset
                    tracker = Tracker()
                    lastFrameNs = 0L
                    fps = 0f
                }
                post(FrameResult(model = asset, inputSize = d.inputSize, provider = d.provider, status = "Ready"))
            } catch (e: Throwable) {
                post(FrameResult(model = asset, status = "Model error: ${e.message}"))
            }
        }
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (paused) { lastFrameNs = 0L; return }
            val bmp0 = image.toBitmap()
            val rot = image.imageInfo.rotationDegrees
            val bmp = if (rot != 0) {
                val m = Matrix().apply { postRotate(rot.toFloat()) }
                Bitmap.createBitmap(bmp0, 0, 0, bmp0.width, bmp0.height, m, true).also { bmp0.recycle() }
            } else bmp0

            val result = synchronized(lock) {
                val d = detector
                if (d == null) { bmp.recycle(); return }
                val t0 = System.nanoTime()
                val dets = d.detect(bmp, conf, iouThreshold)
                val ms = (System.nanoTime() - t0) / 1_000_000
                val now = System.currentTimeMillis()
                val tracks = tracker.update(dets, now)

                val nowNs = System.nanoTime()
                if (lastFrameNs != 0L) {
                    val inst = 1e9f / (nowNs - lastFrameNs)
                    fps = if (fps == 0f) inst else fps * 0.8f + inst * 0.2f
                }
                lastFrameNs = nowNs

                if (anpr.enabled) {
                    val cand = tracks.filter { it.label in VEHICLE_LABELS && anpr.wantsOcr(it, now) }
                        .maxByOrNull { it.box.width() * it.box.height() }
                    if (cand != null) {
                        cropBox(bmp, cand)?.let { anpr.submit(it, cand, gps.curLat, gps.curLon, now, context) }
                    }
                }
                if (captureRequested) {
                    captureRequested = false
                    saveCapture(bmp, tracks, d, now)
                }
                FrameResult(tracks, bmp.width, bmp.height, ms, fps, modelName, d.inputSize, d.provider,
                    LinkedHashMap(tracker.counts), "Running")
            }
            bmp.recycle()
            post(result)
        } catch (e: Throwable) {
            post(FrameResult(status = "Frame error: ${e.message}"))
        } finally {
            image.close()
        }
    }

    private fun cropBox(bmp: Bitmap, t: Track): Bitmap? {
        val l = t.box.left.toInt().coerceIn(0, bmp.width - 1)
        val tp = t.box.top.toInt().coerceIn(0, bmp.height - 1)
        val w = (t.box.right.toInt() - l).coerceAtMost(bmp.width - l)
        val h = (t.box.bottom.toInt() - tp).coerceAtMost(bmp.height - tp)
        if (w < 100 || h < 60) return null
        return Bitmap.createBitmap(bmp, l, tp, w, h)
    }

    private fun saveCapture(bmp: Bitmap, tracks: List<Track>, d: YoloDetector, now: Long) {
        try {
            val annotated = drawAnnotated(bmp, tracks)
            val f = File(store.imageDir("captures"), "capture_$now.jpg")
            FileOutputStream(f).use { annotated.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            annotated.recycle()
            store.insertCapture(f.absolutePath, now, gps.curLat, gps.curLon, d.modelAsset, tracks.size)
            main.post { onMessage("Capture saved") }
        } catch (e: Throwable) {
            main.post { onMessage("Capture failed: ${e.message}") }
        }
    }

    private fun post(r: FrameResult) = main.post { onResult(r) }

    fun shutdown() {
        loader.shutdown()
        synchronized(lock) { detector?.close(); detector = null }
    }
}
