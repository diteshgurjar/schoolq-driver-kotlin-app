package com.educore.driver

import com.educore.driver.ui.DriverTab
import com.educore.driver.ui.DriverViewModel
import com.educore.driver.ui.ShiftPeriod
import com.educore.driver.ui.computeTripDurationLabel
import com.educore.driver.ui.estimateEtaMinutes
import com.educore.driver.ui.formatDistanceText
import com.educore.driver.ui.formatTripClockTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverUiHelpersTest {

    @Test
    fun `bottom navigation contains exact four required tabs`() {
        val tabs = DriverTab.entries.map { it.label }
        assertEquals(listOf("Home", "Students", "History", "Profile"), tabs)
    }

    @Test
    fun `shift period strictly allows morning before noon and evening from noon`() {
        assertEquals(ShiftPeriod.MORNING, DriverViewModel.detectShiftPeriod(7))
        assertEquals(ShiftPeriod.MORNING, DriverViewModel.detectShiftPeriod(11))
        assertEquals(ShiftPeriod.EVENING, DriverViewModel.detectShiftPeriod(12))
        assertEquals(ShiftPeriod.EVENING, DriverViewModel.detectShiftPeriod(17))
    }

    @Test
    fun `production server url uses https live render backend`() {
        assertEquals("https://schoolq-erp-api.onrender.com", DriverViewModel.DEFAULT_SERVER_URL)
        assertTrue(DriverViewModel.DEFAULT_SERVER_URL.startsWith("https://"))
    }

    @Test
    fun `distance and eta formatting handles meters and kilometers accurately`() {
        assertEquals("--", formatDistanceText(null))
        assertEquals("450 m", formatDistanceText(450.0))
        assertEquals("2.4 km", formatDistanceText(2400.0))
        assertEquals(0, estimateEtaMinutes(null, 30.0))
        assertEquals(1, estimateEtaMinutes(450.0, 30.0))
        assertEquals(6, estimateEtaMinutes(3000.0, 30.0))
    }

    @Test
    fun `trip history clock formatting and duration calculation are accurate`() {
        assertEquals("07:15 AM · 29 Dec", formatTripClockTime("2026-12-29 07:15:00"))
        assertEquals("50 min", computeTripDurationLabel("2026-12-29 07:15:00", "2026-12-29 08:05:00", 0))
        assertEquals("1h 15m", computeTripDurationLabel("2026-12-29 07:00:00", "2026-12-29 08:15:00", 75))
    }
}
