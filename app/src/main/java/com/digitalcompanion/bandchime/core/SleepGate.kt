package com.digitalcompanion.bandchime.core

/**
 * 睡眠 / 静音判定扩展口。
 * V1：DndSleepGate（读手机勿扰/睡眠模式）。
 * V2：可组合 HeartRateMotionSleepGate（心率低 + 无步数）。
 */
interface SleepGate {
    fun shouldSuppress(config: com.digitalcompanion.bandchime.model.ChimeConfig): SuppressResult
}

data class SuppressResult(
    val suppressed: Boolean,
    val reason: String
)
