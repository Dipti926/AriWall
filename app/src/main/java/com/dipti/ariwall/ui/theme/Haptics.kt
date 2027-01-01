package com.dipti.ariwall.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Maps Compose's feedback types onto the crispest effect the device supports. Compose's default
 * sends constants that older Android versions silently ignore, and uses the text-cursor tick,
 * which many phones do not implement at all. Honours the system's touch feedback setting.
 */
private class DeviceHaptics(private val view: View) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        view.performHapticFeedback(constantFor(hapticFeedbackType))
    }

    private fun constantFor(type: HapticFeedbackType): Int {
        val api = Build.VERSION.SDK_INT
        val isAndroid14 = api >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val isAndroid11 = api >= Build.VERSION_CODES.R
        return when (type) {
            HapticFeedbackType.LongPress -> HapticFeedbackConstants.LONG_PRESS
            HapticFeedbackType.Confirm ->
                if (isAndroid11) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            HapticFeedbackType.Reject ->
                if (isAndroid11) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            HapticFeedbackType.ToggleOn ->
                if (isAndroid14) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.CONTEXT_CLICK
            HapticFeedbackType.ToggleOff ->
                if (isAndroid14) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
            HapticFeedbackType.SegmentTick ->
                if (isAndroid14) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
            HapticFeedbackType.SegmentFrequentTick ->
                if (isAndroid14) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
            HapticFeedbackType.GestureThresholdActivate ->
                if (isAndroid14) {
                    HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
            else -> HapticFeedbackConstants.CONTEXT_CLICK
        }
    }
}

/** Dialogs and sheets open their own window, which resets haptics, so wrap their content as well. */
@Composable
fun ProvideHaptics(content: @Composable () -> Unit) {
    val view = LocalView.current
    val haptics = remember(view) { DeviceHaptics(view) }
    CompositionLocalProvider(LocalHapticFeedback provides haptics, content = content)
}

fun HapticFeedback.toggle(enabled: Boolean) =
    performHapticFeedback(if (enabled) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
