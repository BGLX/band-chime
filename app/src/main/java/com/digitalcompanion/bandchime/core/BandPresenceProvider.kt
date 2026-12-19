package com.digitalcompanion.bandchime.core

import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * 手环在场状态扩展口。
 * V1：BluetoothBandPresence（探测手环蓝牙连接状态）。
 * V2：可替换为 BridgeWearPresence（同时判断蓝牙连接 + 真实佩戴）。
 */
interface BandPresenceProvider {
    fun checkPresence(config: ChimeConfig): BandPresence
}

data class BandPresence(
    val connected: Boolean,
    val worn: Boolean? = null,
    val label: String
)
