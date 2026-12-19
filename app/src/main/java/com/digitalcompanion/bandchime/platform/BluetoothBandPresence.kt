package com.digitalcompanion.bandchime.platform

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.digitalcompanion.bandchime.core.BandPresence
import com.digitalcompanion.bandchime.core.BandPresenceProvider
import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * V1 手环在场检测：通过已配对蓝牙设备列表 + 隐藏/标准连接状态反射探测手环是否连接。
 * 二期若接入 Notify/Gadgetbridge，可替换成同时包含 worn（佩戴）状态的实现。
 */
class BluetoothBandPresence(private val context: Context) : BandPresenceProvider {

    override fun checkPresence(config: ChimeConfig): BandPresence {
        if (!hasBluetoothConnectPermission()) {
            return BandPresence(
                connected = false,
                worn = null,
                label = "未授予蓝牙权限"
            )
        }

        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return BandPresence(false, null, "系统无蓝牙服务")
        val adapter = manager.adapter
            ?: return BandPresence(false, null, "设备不支持蓝牙")
        if (!adapter.isEnabled) {
            return BandPresence(false, null, "蓝牙已关闭")
        }

        val keywords = config.bandNameKeywords
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        val matched = try {
            adapter.bondedDevices.orEmpty().filter { device ->
                val name = runCatching { device.name }.getOrNull().orEmpty().lowercase()
                keywords.any { kw -> name.contains(kw) }
            }
        } catch (_: SecurityException) {
            return BandPresence(false, null, "蓝牙权限不足")
        }

        if (matched.isEmpty()) {
            return BandPresence(false, null, "未找到匹配的手环配对记录")
        }

        val connectedDevice = matched.firstOrNull { isDeviceConnected(it) }
        return if (connectedDevice != null) {
            val name = runCatching { connectedDevice.name }.getOrNull().orEmpty().ifBlank { "小米手环" }
            BandPresence(connected = true, worn = null, label = "已连接：$name")
        } else {
            BandPresence(connected = false, worn = null, label = "手环未连接")
        }
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        // 标准公开 API 无法直接查询 BLE/GATT 外设全局连接态，此处使用系统广泛可用的只读方法兜底
        return runCatching {
            val method = device.javaClass.getMethod("isConnected")
            (method.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
