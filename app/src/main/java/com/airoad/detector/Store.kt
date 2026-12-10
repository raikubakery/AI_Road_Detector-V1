package com.airoad.detector

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File

data class PlateRecord(
    val id: Long, val plate: String, val confidence: Int, val vehicle: String,
    val timeMs: Long, val lat: Double?, val lon: Double?, val imagePath: String?
) { val uncertain: Boolean get() = confidence < 70 }

data class CaptureRecord(
    val id: Long, val path: String, val timeMs: Long, val lat: Double?, val lon: Double?,
    val model: String, val objects: Int
)

/** Local SQLite storage. Nothing leaves the device. */
class Store(private val ctx: Context) : SQLiteOpenHelper(ctx, "roadguard.db", null, 1) {

    /** Bumped on every write so Compose screens can reload. */
    var version by mutableIntStateOf(0)
        private set

    private val main = Handler(Looper.getMainLooper())
    private fun bump() { main.post { version++ } }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE plates(id INTEGER PRIMARY KEY AUTOINCREMENT, plate TEXT, conf INTEGER, vehicle TEXT, time INTEGER, lat REAL, lon REAL, image TEXT)")
        db.execSQL("CREATE TABLE captures(id INTEGER PRIMARY KEY AUTOINCREMENT, path TEXT, time INTEGER, lat REAL, lon REAL, model TEXT, objects INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insertPlate(plate: String, conf: Int, vehicle: String, timeMs: Long, lat: Double?, lon: Double?, image: String?): Long {
        val cv = ContentValues().apply {
            put("plate", plate); put("conf", conf); put("vehicle", vehicle); put("time", timeMs)
            put("lat", lat); put("lon", lon); put("image", image)
        }
        val id = writableDatabase.insert("plates", null, cv)
        bump()
        return id
    }

    fun updatePlate(id: Long, plate: String, conf: Int, keepMaxConf: Boolean) {
        val sql = if (keepMaxConf) "UPDATE plates SET plate=?, conf=MAX(conf, ?) WHERE id=?"
        else "UPDATE plates SET plate=?, conf=? WHERE id=?"
        writableDatabase.execSQL(sql, arrayOf<Any?>(plate, conf, id))
        bump()
    }

    fun recentPlateId(plate: String, sinceMs: Long): Long? {
        readableDatabase.rawQuery(
            "SELECT id FROM plates WHERE plate=? AND time>=? ORDER BY time DESC LIMIT 1",
            arrayOf(plate, sinceMs.toString())
        ).use { c -> return if (c.moveToFirst()) c.getLong(0) else null }
    }

    fun plates(): List<PlateRecord> {
        val out = ArrayList<PlateRecord>()
        readableDatabase.rawQuery("SELECT id,plate,conf,vehicle,time,lat,lon,image FROM plates ORDER BY time DESC", null).use { c ->
            while (c.moveToNext()) {
                out.add(PlateRecord(
                    c.getLong(0), c.getString(1), c.getInt(2), c.getString(3), c.getLong(4),
                    if (c.isNull(5)) null else c.getDouble(5), if (c.isNull(6)) null else c.getDouble(6),
                    if (c.isNull(7)) null else c.getString(7)
                ))
            }
        }
        return out
    }

    fun deletePlate(id: Long) {
        plates().firstOrNull { it.id == id }?.imagePath?.let { runCatching { File(it).delete() } }
        writableDatabase.delete("plates", "id=?", arrayOf(id.toString()))
        bump()
    }

    fun deleteAllPlates() {
        plates().forEach { p -> p.imagePath?.let { runCatching { File(it).delete() } } }
        writableDatabase.delete("plates", null, null)
        bump()
    }

    fun insertCapture(path: String, timeMs: Long, lat: Double?, lon: Double?, model: String, objects: Int) {
        val cv = ContentValues().apply {
            put("path", path); put("time", timeMs); put("lat", lat); put("lon", lon)
            put("model", model); put("objects", objects)
        }
        writableDatabase.insert("captures", null, cv)
        bump()
    }

    fun captures(): List<CaptureRecord> {
        val out = ArrayList<CaptureRecord>()
        readableDatabase.rawQuery("SELECT id,path,time,lat,lon,model,objects FROM captures ORDER BY time DESC", null).use { c ->
            while (c.moveToNext()) {
                out.add(CaptureRecord(
                    c.getLong(0), c.getString(1), c.getLong(2),
                    if (c.isNull(3)) null else c.getDouble(3), if (c.isNull(4)) null else c.getDouble(4),
                    c.getString(5), c.getInt(6)
                ))
            }
        }
        return out
    }

    fun deleteCapture(rec: CaptureRecord) {
        runCatching { File(rec.path).delete() }
        writableDatabase.delete("captures", "id=?", arrayOf(rec.id.toString()))
        bump()
    }

    fun imageDir(name: String): File = File(ctx.filesDir, name).apply { mkdirs() }
}
