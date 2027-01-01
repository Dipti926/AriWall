package com.dipti.ariwall.data.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.UserSettings
import java.util.concurrent.TimeUnit

/**
 * Triggers automatic wallpaper changes in two independent ways:
 *
 * - an alarm at the due time, which Android delivers even while the phone is dozing;
 * - a periodic WorkManager check without constraints, in case the alarm was lost.
 *
 * Downloads are separate work, so waiting for Wi-Fi never holds up the change itself.
 */
object AutoRotateScheduler {

    /**
     * Brings alarm and background work in line with the stored settings. Safe to call at any time.
     * Pins down the due time first if it is missing or was invalidated by a clock change.
     */
    suspend fun sync(context: Context, preferences: UserPreferencesRepository) {
        var settings = preferences.getCurrentSettings()
        if (settings.autoRotateEnabled) {
            val due = RotationSchedule.effectiveDue(
                System.currentTimeMillis(), settings.autoRotateNextDueAtMs, settings.autoRotateIntervalMinutes,
            )
            if (due != settings.autoRotateNextDueAtMs) {
                preferences.updateAutoRotateNextDueAt(due)
                settings = settings.copy(autoRotateNextDueAtMs = due)
            }
        }
        apply(context, settings)
    }

    private fun apply(context: Context, settings: UserSettings) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!settings.autoRotateEnabled) {
            cancelAlarm(context)
            workManager.cancelUniqueWork(WallpaperAutoRotateWorker.UNIQUE_PERIODIC_WORK_NAME)
            workManager.cancelUniqueWork(WORK_IF_DUE)
            workManager.cancelUniqueWork(WORK_WAIT_FOR_NETWORK)
            workManager.cancelUniqueWork(WORK_PREFETCH)
            return
        }

        val interval = settings.autoRotateIntervalMinutes
        val now = System.currentTimeMillis()
        setAlarm(context, settings)

        val checkEveryMinutes = interval.coerceIn(MIN_CHECK_MINUTES, MAX_CHECK_MINUTES).toLong()
        workManager.enqueueUniquePeriodicWork(
            WallpaperAutoRotateWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WallpaperAutoRotateWorker>(checkEveryMinutes, TimeUnit.MINUTES).build(),
        )
        if (RotationSchedule.isDue(now, settings.autoRotateNextDueAtMs, interval)) {
            enqueueIfDue(context)
        }
        enqueuePrefetch(context, settings.autoRotateAllowMetered)
    }

    fun setAlarm(context: Context, settings: UserSettings) {
        val now = System.currentTimeMillis()
        val interval = settings.autoRotateIntervalMinutes
        // An overdue change is already being worked on, or waiting for a network. Checking back
        // later instead of immediately keeps that from turning into a tight loop.
        val triggerAt = if (RotationSchedule.isDue(now, settings.autoRotateNextDueAtMs, interval)) {
            now + OVERDUE_RECHECK_MS
        } else {
            RotationSchedule.effectiveDue(now, settings.autoRotateNextDueAtMs, interval)
        }
        alarmManager(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarmIntent(context))
    }

    /** Runs the change as soon as possible if the stored due time has passed. */
    fun enqueueIfDue(context: Context) {
        val request = OneTimeWorkRequestBuilder<WallpaperAutoRotateWorker>()
            .expeditedWhereSupported()
            .setBackoffCriteria(BackoffPolicy.LINEAR, RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_IF_DUE, ExistingWorkPolicy.KEEP, request)
    }

    /** Completes an overdue change once a permitted network is available. */
    fun enqueueWhenNetworkReturns(context: Context, allowMetered: Boolean) {
        val request = OneTimeWorkRequestBuilder<WallpaperAutoRotateWorker>()
            .setConstraints(networkConstraints(allowMetered))
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_WAIT_FOR_NETWORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun enqueuePrefetch(context: Context, allowMetered: Boolean, replace: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<WallpaperAutoRotateWorker>()
            .setInputData(workDataOf(WallpaperAutoRotateWorker.KEY_MODE to WallpaperAutoRotateWorker.MODE_PREFETCH))
            .setConstraints(networkConstraints(allowMetered, batteryNotLow = true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            WORK_PREFETCH,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun rotateNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WallpaperAutoRotateWorker>()
            .setInputData(workDataOf(WallpaperAutoRotateWorker.KEY_MODE to WallpaperAutoRotateWorker.MODE_FORCE))
            .expeditedWhereSupported()
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            WallpaperAutoRotateWorker.UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun cancelAlarm(context: Context) {
        alarmManager(context).cancel(alarmIntent(context))
    }

    private fun alarmManager(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context.applicationContext,
        0,
        Intent(context.applicationContext, AutoRotateReceiver::class.java)
            .setAction(AutoRotateReceiver.ACTION_ROTATION_DUE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun networkConstraints(allowMetered: Boolean, batteryNotLow: Boolean = false) = Constraints.Builder()
        .setRequiresBatteryNotLow(batteryNotLow)
        .setRequiredNetworkType(if (allowMetered) NetworkType.CONNECTED else NetworkType.UNMETERED)
        .build()

    /** Before Android 12, expedited work would have to show a notification. */
    private fun OneTimeWorkRequest.Builder.expeditedWhereSupported() = apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
    }

    private const val WORK_IF_DUE = "ariwall_auto_rotate_if_due"
    private const val WORK_WAIT_FOR_NETWORK = "ariwall_auto_rotate_wait_network"
    private const val WORK_PREFETCH = "ariwall_auto_rotate_prefetch"
    private const val MIN_CHECK_MINUTES = 15
    private const val MAX_CHECK_MINUTES = 6 * 60
    private const val RETRY_MINUTES = 10L
    private const val OVERDUE_RECHECK_MS = 30L * 60L * 1000L
}
