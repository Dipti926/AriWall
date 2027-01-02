package com.dipti.ariwall.data.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dipti.ariwall.AriWallApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles the rotation alarm, and restores the schedule after a reboot, app update or clock change
 * (alarms do not survive the first two).
 */
class AutoRotateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as? AriWallApplication)?.container ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // A pre-downloaded wallpaper applies well within the time a receiver is given. If
                // it does not, the work scheduled below finishes the job.
                withTimeoutOrNull(APPLY_BUDGET_MS) {
                    if (intent.action == ACTION_ROTATION_DUE) {
                        container.wallpaperRotationEngine.rotate(force = false, allowDownload = false)
                    }
                }
                AutoRotateScheduler.sync(context.applicationContext, container.userPreferencesRepository)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_ROTATION_DUE = "com.dipti.ariwall.action.ROTATION_DUE"
        private const val APPLY_BUDGET_MS = 7_000L
    }
}
