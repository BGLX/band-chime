package com.digitalcompanion.bandchime.platform

import android.app.NotificationManager
import android.content.Context
import com.digitalcompanion.bandchime.core.SleepGate
import com.digitalcompanion.bandchime.core.SuppressResult
import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * V1 睡眠/勿扰兜底：读取手机系统勿扰状态。
 * 二期可与 HeartRateMotionSleepGate 组合（任一判定为睡则跳过）。
 */
class DndSleepGate(private val context: Context) : SleepGate {
    override fun shouldSuppress(config: ChimeConfig): SuppressResult {
        if (!config.respectDnd) {
            return SuppressResult(false, "未启用勿扰跳过")
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val filter = nm.currentInterruptionFilter
        val dndActive = filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        return if (dndActive) {
            SuppressResult(true, "手机处于勿扰/睡眠模式")
        } else {
            SuppressResult(false, "正常状态")
        }
    }
}
