package com.example.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

@Stable
class HapticController(
    private val vibrator: Vibrator?,
    private val view: View,
    private val enabledProvider: () -> Boolean
) {
    fun tap() {
        if (!enabledProvider()) return
        triggerVibration(
            durationWithAmplitudeMs = 18L,
            amplitude = 195,
            durationFallbackMs = 25L,
            viewFallbackConstant = HapticFeedbackConstants.KEYBOARD_TAP
        )
    }

    fun longPress() {
        if (!enabledProvider()) return
        triggerVibration(
            durationWithAmplitudeMs = 38L,
            amplitude = 235,
            durationFallbackMs = 42L,
            viewFallbackConstant = HapticFeedbackConstants.LONG_PRESS
        )
    }

    private fun triggerVibration(
        durationWithAmplitudeMs: Long,
        amplitude: Int,
        durationFallbackMs: Long,
        viewFallbackConstant: Int
    ) {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = if (vib.hasAmplitudeControl()) {
                        VibrationEffect.createOneShot(durationWithAmplitudeMs, amplitude)
                    } else {
                        VibrationEffect.createOneShot(durationFallbackMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                    vib.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(durationFallbackMs)
                }
                return
            } catch (_: Exception) {
                // Fall through to View haptic feedback if Vibrator throws on restricted ROMs
            }
        }
        view.performHapticFeedback(viewFallbackConstant)
    }
}

@Composable
fun rememberHapticController(enabled: Boolean): HapticController {
    val context = LocalContext.current
    val view = LocalView.current
    val latestEnabled by rememberUpdatedState(enabled)

    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    return remember(vibrator, view) {
        HapticController(
            vibrator = vibrator,
            view = view,
            enabledProvider = { latestEnabled }
        )
    }
}
