package com.xiaomi.moneymanager.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides crisp tactile feedback using predefined VibrationEffects (HyperOS / RichTap compatible)
 * with graceful fallback for older APIs or devices without a vibrator.
 */
class HapticFeedbackHelper(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.applicationContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun tick() {
        vibratePredefinedOrOneShot(
            predefinedId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else -1,
            fallbackDurationMs = 10L,
            fallbackAmplitude = 70
        )
    }

    fun click() {
        vibratePredefinedOrOneShot(
            predefinedId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_CLICK else -1,
            fallbackDurationMs = 18L,
            fallbackAmplitude = 130
        )
    }

    fun heavyClick() {
        vibratePredefinedOrOneShot(
            predefinedId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_HEAVY_CLICK else -1,
            fallbackDurationMs = 28L,
            fallbackAmplitude = 190
        )
    }

    private fun vibratePredefinedOrOneShot(
        predefinedId: Int,
        fallbackDurationMs: Long,
        fallbackAmplitude: Int
    ) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && predefinedId >= 0) {
                v.vibrate(VibrationEffect.createPredefined(predefinedId))
            } else {
                v.vibrate(VibrationEffect.createOneShot(fallbackDurationMs, fallbackAmplitude))
            }
        } catch (_: Throwable) {
            // Ignore hardware haptic failures on restricted devices
        }
    }
}
