package com.digitalcompanion.bandchime.platform

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.digitalcompanion.bandchime.core.ChimeOutput
import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * 手机端兜底输出：精准短振三下（振 220 ms、停 140 ms、振 220 ms、停 140 ms、振 220 ms）。
 * 兼容无振幅控制机型，并显式声明 ALARM 用途，避免静音/触感关闭时被系统吞掉。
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

        val timings = longArrayOf(0, 220, 140, 220, 140, 220)
        val effect = if (vibrator.hasAmplitudeControl()) {
            val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, attrs)
        }
    }
}
