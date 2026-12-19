package com.digitalcompanion.bandchime.platform

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.digitalcompanion.bandchime.core.ChimeOutput
import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * 手机端兜底输出：精准短振三下（振 180 ms、停 150 ms、振 180 ms、停 150 ms、振 180 ms）。
 */
class PhoneVibratorOutput(private val context: Context) : ChimeOutput {
    override fun trigger(hour: Int, config: ChimeConfig, isTest: Boolean) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0, 180, 150, 180, 150, 180)
        val amplitudes = intArrayOf(0, 220, 0, 220, 0, 220)
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        vibrator.vibrate(effect)
    }
}
