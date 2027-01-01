package com.dipti.ariwall.domain.model

/** Pure timing rules for automatic wallpaper changes. */
object RotationSchedule {
    const val MIN_INTERVAL_MINUTES = 15
    const val MAX_INTERVAL_MINUTES = 7 * 24 * 60

    private const val MINUTE_MS = 60_000L

    /** Android may deliver an alarm slightly early relative to our own clock reading. */
    private const val EARLY_TOLERANCE_MS = 30_000L

    fun intervalMs(intervalMinutes: Int): Long =
        intervalMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES) * MINUTE_MS

    fun isDue(nowMs: Long, nextDueMs: Long?, intervalMinutes: Int): Boolean =
        nowMs + EARLY_TOLERANCE_MS >= effectiveDue(nowMs, nextDueMs, intervalMinutes)

    /**
     * The due time to act on. A missing value means "start counting now", and one further away than
     * a whole interval can only come from a clock change, so it is pulled back in.
     */
    fun effectiveDue(nowMs: Long, nextDueMs: Long?, intervalMinutes: Int): Long {
        val latest = nowMs + intervalMs(intervalMinutes)
        return nextDueMs?.coerceAtMost(latest) ?: latest
    }

    /** Keeps the original rhythm after a change that ran a little late, without bunching up missed ones. */
    fun nextAfterRotation(nowMs: Long, previousDueMs: Long?, intervalMinutes: Int): Long {
        val interval = intervalMs(intervalMinutes)
        val onRhythm = previousDueMs?.plus(interval)
        return if (onRhythm != null && onRhythm > nowMs + interval / 2 && onRhythm <= nowMs + interval) {
            onRhythm
        } else {
            nowMs + interval
        }
    }

    fun formatInterval(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}
