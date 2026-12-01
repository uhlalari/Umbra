package dev.uhlalari.umbra.core.hardware

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    fun heartbeat(intensity: Float) {
        val amplitude = (intensity.coerceIn(0.1f, 1f) * 255).toInt()
        vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 45, 90, 65),
                intArrayOf(0, amplitude, 0, (amplitude * 0.7f).toInt()),
                -1,
            ),
        )
    }

    fun tick() = vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))

    fun collected() = vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))

    fun warning() = vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))

    private fun vibrate(effect: VibrationEffect) {
        val target = vibrator?.takeIf { it.hasVibrator() } ?: return
        target.vibrate(effect)
    }
}
