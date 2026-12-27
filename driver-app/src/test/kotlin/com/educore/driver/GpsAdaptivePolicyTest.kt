package com.educore.driver

import com.educore.driver.gps.GpsAdaptivePolicy
import com.google.android.gms.location.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsAdaptivePolicyTest {

    @Test
    fun `interval adapts between moving, stationary, and paused trips`() {
        assertEquals(GpsAdaptivePolicy.ACTIVE_INTERVAL_MS, GpsAdaptivePolicy.intervalForSpeed(28.0, tripPaused = false))
        assertEquals(GpsAdaptivePolicy.STATIONARY_INTERVAL_MS, GpsAdaptivePolicy.intervalForSpeed(1.2, tripPaused = false))
        assertEquals(0L, GpsAdaptivePolicy.intervalForSpeed(40.0, tripPaused = true))
    }

    @Test
    fun `power priority switches to balanced when stationary`() {
        assertEquals(Priority.PRIORITY_HIGH_ACCURACY, GpsAdaptivePolicy.priorityForSpeed(15.0))
        assertEquals(Priority.PRIORITY_BALANCED_POWER_ACCURACY, GpsAdaptivePolicy.priorityForSpeed(0.5))
    }

    @Test
    fun `ping filter rejects zero-zero coordinates and poor accuracy`() {
        assertFalse(
            GpsAdaptivePolicy.shouldAcceptPing(
                lastLat = null, lastLng = null, lastPingAtMs = 0L,
                newLat = 0.0, newLng = 0.0, newSpeedKmh = 20.0,
                accuracyMeters = 10.0, nowMs = 1_000_000L
            )
        )
        assertFalse(
            GpsAdaptivePolicy.shouldAcceptPing(
                lastLat = 28.4595, lastLng = 77.0266, lastPingAtMs = 1_000_000L,
                newLat = 28.4600, newLng = 77.0270, newSpeedKmh = 20.0,
                accuracyMeters = 250.0, nowMs = 1_030_000L
            )
        )
    }

    @Test
    fun `ping filter suppresses jitter inside minimum interval and accepts moved fix`() {
        val baseTime = 1_000_000L
        assertFalse(
            GpsAdaptivePolicy.shouldAcceptPing(
                lastLat = 28.4595, lastLng = 77.0266, lastPingAtMs = baseTime,
                newLat = 28.45951, newLng = 77.02661, newSpeedKmh = 25.0,
                accuracyMeters = 10.0, nowMs = baseTime + 5_000L
            )
        )
        assertTrue(
            GpsAdaptivePolicy.shouldAcceptPing(
                lastLat = 28.4595, lastLng = 77.0266, lastPingAtMs = baseTime,
                newLat = 28.4598, newLng = 77.0266, newSpeedKmh = 25.0,
                accuracyMeters = 12.0, nowMs = baseTime + 13_000L
            )
        )
    }
}
