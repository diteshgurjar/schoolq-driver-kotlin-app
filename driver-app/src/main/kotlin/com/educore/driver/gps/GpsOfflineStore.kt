package com.educore.driver.gps

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.android.gms.location.Priority
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class QueuedGpsPing(
    val id: Long = 0,
    val clientPingId: String = UUID.randomUUID().toString(),
    val busId: Int,
    val tripId: Int,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val headingDeg: Double,
    val accuracyMeters: Double,
    val batteryPercent: Int,
    val recordedAtEpochMs: Long
)

/**
 * Battery-adaptive GPS sampling policy.
 * Balances live parent/admin map accuracy while bus is moving against lower-power
 * balanced updates when stationary, paused, or parked.
 */
object GpsAdaptivePolicy {
    const val ACTIVE_INTERVAL_MS = 20_000L
    const val MIN_ACTIVE_INTERVAL_MS = 12_000L
    const val STATIONARY_INTERVAL_MS = 60_000L
    const val STATIONARY_SPEED_THRESHOLD_KMH = 3.0
    const val MOVING_MIN_DISPLACEMENT_METERS = 12.0
    const val STATIONARY_MIN_DISPLACEMENT_METERS = 25.0
    const val MAX_ACCEPTABLE_ACCURACY_METERS = 150.0
    const val BATCH_UPLOAD_LIMIT = 20

    fun isStationary(speedKmh: Double): Boolean = speedKmh < STATIONARY_SPEED_THRESHOLD_KMH

    fun intervalForSpeed(speedKmh: Double, tripPaused: Boolean): Long {
        if (tripPaused) return 0L
        return if (isStationary(speedKmh)) STATIONARY_INTERVAL_MS else ACTIVE_INTERVAL_MS
    }

    fun priorityForSpeed(speedKmh: Double): Int {
        return if (isStationary(speedKmh)) {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        } else {
            Priority.PRIORITY_HIGH_ACCURACY
        }
    }

    fun minDisplacementForSpeed(speedKmh: Double): Double {
        return if (isStationary(speedKmh)) {
            STATIONARY_MIN_DISPLACEMENT_METERS
        } else {
            MOVING_MIN_DISPLACEMENT_METERS
        }
    }

    fun shouldAcceptPing(
        lastLat: Double?,
        lastLng: Double?,
        lastPingAtMs: Long,
        newLat: Double,
        newLng: Double,
        newSpeedKmh: Double,
        accuracyMeters: Double,
        nowMs: Long
    ): Boolean {
        if (newLat == 0.0 && newLng == 0.0) return false
        if (accuracyMeters > MAX_ACCEPTABLE_ACCURACY_METERS) return false
        if (lastLat == null || lastLng == null || lastPingAtMs == 0L) return true
        val elapsedMs = nowMs - lastPingAtMs
        val minInterval = intervalForSpeed(newSpeedKmh, tripPaused = false)
        if (elapsedMs >= minInterval) return true
        val distMeters = haversineMeters(lastLat, lastLng, newLat, newLng)
        return distMeters >= minDisplacementForSpeed(newSpeedKmh) && elapsedMs >= MIN_ACTIVE_INTERVAL_MS
    }

    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}

class GpsOfflineStore(context: Context) : SQLiteOpenHelper(context, "driver_gps_queue.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS gps_queue (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                client_ping_id TEXT UNIQUE NOT NULL,
                bus_id INTEGER NOT NULL,
                trip_id INTEGER NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                speed_kmh REAL NOT NULL,
                heading_deg REAL NOT NULL,
                accuracy_meters REAL NOT NULL,
                battery_percent INTEGER NOT NULL DEFAULT -1,
                recorded_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS offline_actions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                action_endpoint TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE gps_queue ADD COLUMN battery_percent INTEGER NOT NULL DEFAULT -1")
            }
        }
        if (oldVersion < 3) {
            runCatching {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_actions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        action_endpoint TEXT NOT NULL,
                        payload_json TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        created_at_ms INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }

    @Synchronized
    fun enqueue(ping: QueuedGpsPing) {
        val db = writableDatabase
        val count = pendingCount()
        if (count >= MAX_QUEUE_ROWS) {
            // Keep queue bounded if offline for days
            db.execSQL(
                "DELETE FROM gps_queue WHERE id IN (SELECT id FROM gps_queue ORDER BY id ASC LIMIT ?)",
                arrayOf((count - MAX_QUEUE_ROWS + 25).toString())
            )
        }
        val values = ContentValues().apply {
            put("client_ping_id", ping.clientPingId)
            put("bus_id", ping.busId)
            put("trip_id", ping.tripId)
            put("latitude", ping.latitude)
            put("longitude", ping.longitude)
            put("speed_kmh", ping.speedKmh)
            put("heading_deg", ping.headingDeg)
            put("accuracy_meters", ping.accuracyMeters)
            put("battery_percent", ping.batteryPercent)
            put("recorded_at_ms", ping.recordedAtEpochMs)
        }
        db.insertWithOnConflict("gps_queue", null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    @Synchronized
    fun peekBatch(limit: Int = GpsAdaptivePolicy.BATCH_UPLOAD_LIMIT): List<QueuedGpsPing> {
        val result = mutableListOf<QueuedGpsPing>()
        readableDatabase.rawQuery(
            "SELECT id, client_ping_id, bus_id, trip_id, latitude, longitude, speed_kmh, heading_deg, accuracy_meters, battery_percent, recorded_at_ms FROM gps_queue ORDER BY id ASC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += QueuedGpsPing(
                    id = cursor.getLong(0),
                    clientPingId = cursor.getString(1),
                    busId = cursor.getInt(2),
                    tripId = cursor.getInt(3),
                    latitude = cursor.getDouble(4),
                    longitude = cursor.getDouble(5),
                    speedKmh = cursor.getDouble(6),
                    headingDeg = cursor.getDouble(7),
                    accuracyMeters = cursor.getDouble(8),
                    batteryPercent = cursor.getInt(9),
                    recordedAtEpochMs = cursor.getLong(10)
                )
            }
        }
        return result
    }

    @Synchronized
    fun deleteIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.delete("gps_queue", "id IN ($placeholders)", ids.map { it.toString() }.toTypedArray())
    }

    @Synchronized
    fun pendingCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM gps_queue", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun clearAll() {
        writableDatabase.delete("gps_queue", null, null)
        writableDatabase.delete("offline_actions", null, null)
    }

    @Synchronized
    fun enqueueAction(endpoint: String, payloadJson: String, description: String) {
        val values = ContentValues().apply {
            put("action_endpoint", endpoint)
            put("payload_json", payloadJson)
            put("description", description)
            put("created_at_ms", System.currentTimeMillis())
        }
        writableDatabase.insert("offline_actions", null, values)
    }

    @Synchronized
    fun peekActions(limit: Int = 50): List<com.educore.driver.data.OfflinePendingAction> {
        val list = mutableListOf<com.educore.driver.data.OfflinePendingAction>()
        readableDatabase.rawQuery(
            "SELECT id, action_endpoint, payload_json, description, created_at_ms FROM offline_actions ORDER BY id ASC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += com.educore.driver.data.OfflinePendingAction(
                    id = c.getLong(0),
                    actionEndpoint = c.getString(1),
                    payloadJson = c.getString(2),
                    description = c.getString(3),
                    createdAtMs = c.getLong(4)
                )
            }
        }
        return list
    }

    @Synchronized
    fun deleteAction(id: Long) {
        writableDatabase.delete("offline_actions", "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun pendingActionCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM offline_actions", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private companion object {
        const val MAX_QUEUE_ROWS = 1000
    }
}
