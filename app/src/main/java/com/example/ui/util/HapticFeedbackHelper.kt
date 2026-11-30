package com.example.ui.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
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
            durationWithAmplitudeMs = 28L,
            amplitude = 240,
            durationFallbackMs = 30L,
            predefinedEffectId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.EFFECT_CLICK
            } else {
                -1
            },
            viewFallbackConstant = HapticFeedbackConstants.KEYBOARD_TAP
        )
    }

    fun longPress() {
        if (!enabledProvider()) return
        triggerVibration(
            durationWithAmplitudeMs = 45L,
            amplitude = 255,
            durationFallbackMs = 48L,
            predefinedEffectId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.EFFECT_HEAVY_CLICK
            } else {
                -1
            },
            viewFallbackConstant = HapticFeedbackConstants.LONG_PRESS
        )
    }

    private fun triggerVibration(
        durationWithAmplitudeMs: Long,
        amplitude: Int,
        durationFallbackMs: Long,
        predefinedEffectId: Int,
        viewFallbackConstant: Int
    ) {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val effect = createBestEffect(
                        vib = vib,
                        durationWithAmplitudeMs = durationWithAmplitudeMs,
                        amplitude = amplitude,
                        durationFallbackMs = durationFallbackMs,
                        predefinedEffectId = predefinedEffectId
                    )
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build()
                    vib.vibrate(effect, attrs)
                    return
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = createBestEffect(
                        vib = vib,
                        durationWithAmplitudeMs = durationWithAmplitudeMs,
                        amplitude = amplitude,
                        durationFallbackMs = durationFallbackMs,
                        predefinedEffectId = predefinedEffectId
                    )
                    @Suppress("DEPRECATION")
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    @Suppress("DEPRECATION")
                    vib.vibrate(effect, audioAttrs)
                    return
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(durationFallbackMs)
                    return
                }
            } catch (_: Exception) {
            }
        }
        view.performHapticFeedback(
            viewFallbackConstant,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )
    }

    private fun createBestEffect(
        vib: Vibrator,
        durationWithAmplitudeMs: Long,
        amplitude: Int,
        durationFallbackMs: Long,
        predefinedEffectId: Int
    ): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && predefinedEffectId >= 0) {
            if (vib.areAllEffectsSupported(predefinedEffectId) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES) {
                return VibrationEffect.createPredefined(predefinedEffectId)
            }
        }
        return if (vib.hasAmplitudeControl()) {
            VibrationEffect.createOneShot(durationWithAmplitudeMs, amplitude)
        } else {
            VibrationEffect.createOneShot(durationFallbackMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }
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
