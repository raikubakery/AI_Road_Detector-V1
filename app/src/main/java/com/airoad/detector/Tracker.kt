package com.airoad.detector

import android.graphics.RectF

data class Track(
    val id: Int,
    val label: String,
    var box: RectF,
    var score: Float,
    var hits: Int,
    var misses: Int,
    val firstSeenMs: Long,
    var lastSeenMs: Long
)

/**
 * Lightweight IoU tracker (greedy matching, same-class only).
 * Each object is counted once, after it has been seen in MIN_HITS_TO_COUNT frames.
 */
class Tracker(private val maxMisses: Int = 15, private val matchIou: Float = 0.3f) {

    private var nextId = 1
    private val tracks = ArrayList<Track>()
    val counts = LinkedHashMap<String, Int>()

    fun update(detections: List<Detection>, nowMs: Long): List<Track> {
        data class Pair3(val iou: Float, val t: Int, val d: Int)
        val pairs = ArrayList<Pair3>()
        for ((ti, t) in tracks.withIndex()) for ((di, d) in detections.withIndex()) {
            if (t.label == d.label) {
                val o = iou(t.box, d.box)
                if (o >= matchIou) pairs.add(Pair3(o, ti, di))
            }
        }
        pairs.sortByDescending { it.iou }
        val usedT = HashSet<Int>()
        val usedD = HashSet<Int>()
        for (p in pairs) {
            if (p.t in usedT || p.d in usedD) continue
            usedT.add(p.t); usedD.add(p.d)
            val t = tracks[p.t]; val d = detections[p.d]
            t.box = d.box; t.score = d.score; t.hits++; t.misses = 0; t.lastSeenMs = nowMs
            if (t.hits == MIN_HITS_TO_COUNT) counts[t.label] = (counts[t.label] ?: 0) + 1
        }
        for ((ti, t) in tracks.withIndex()) if (ti !in usedT) t.misses++
        tracks.removeAll { it.misses > maxMisses }
        for ((di, d) in detections.withIndex()) {
            if (di in usedD) continue
            tracks.add(Track(nextId++, d.label, d.box, d.score, 1, 0, nowMs, nowMs))
        }
        return tracks.filter { it.misses == 0 && it.hits >= 2 }.map { it.copy(box = RectF(it.box)) }
    }

    companion object { const val MIN_HITS_TO_COUNT = 3 }
}
