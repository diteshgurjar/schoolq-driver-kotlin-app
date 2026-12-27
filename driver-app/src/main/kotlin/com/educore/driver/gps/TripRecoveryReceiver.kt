package com.educore.driver.gps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores foreground GPS tracking after device reboot or unexpected task removal
 * whenever an active non-paused trip was still running.
 */
class TripRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == ACTION_RECOVER_TRIP) {
            DriverLocationService.ensureRecoveryIfActive(context.applicationContext)
        }
    }

    companion object {
        const val ACTION_RECOVER_TRIP = "com.educore.driver.ACTION_RECOVER_TRIP"
    }
}
