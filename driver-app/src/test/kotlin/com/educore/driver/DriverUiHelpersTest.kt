package com.educore.driver

import com.educore.driver.ui.DriverTab
import com.educore.driver.ui.DriverViewModel
import com.educore.driver.ui.estimateEtaMinutes
import com.educore.driver.ui.formatDistanceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverUiHelpersTest {

    @Test
    fun `bottom navigation contains exact four required tabs`() {
        val tabs = DriverTab.entries.map { it.label }
        assertEquals(listOf("Home", "Navigation", "Students", "Profile"), tabs)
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
}
