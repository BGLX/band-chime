package com.digitalcompanion.bandchime.core

import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * 报时输出通道扩展口。
 * V1：NotificationBurstOutput（推给小米运动健康）、PhoneVibratorOutput（手机短振三下）。
 * V2：可新增 NotifyBridgeOutput / GadgetbridgeOutput 直接向手环下发三下振动波形。
 */
interface ChimeOutput {
    fun trigger(hour: Int, config: ChimeConfig, isTest: Boolean = false)
}
