package com.digitalcompanion.bandchime.platform

import android.content.Context
import com.digitalcompanion.bandchime.core.BandPresenceProvider
import com.digitalcompanion.bandchime.core.ChimeOutput
import com.digitalcompanion.bandchime.core.ScheduleEvaluator
import com.digitalcompanion.bandchime.core.SleepGate
import com.digitalcompanion.bandchime.model.ChimeConfig
import java.time.ZonedDateTime

/**
 * 串联调度核心与各扩展接口。
 * 二期更换「手环振动桥 / 佩戴检测 / 心率睡眠兜底」时，只需在此替换注入实现类。
 */
class ChimeExecutor(
    context: Context,
    private val sleepGate: SleepGate = DndSleepGate(context),
    private val bandPresenceProvider: BandPresenceProvider = BluetoothBandPresence(context),
    private val bandOutput: ChimeOutput = NotificationBurstOutput(context),
    private val phoneOutput: ChimeOutput = PhoneVibratorOutput(context)
) {

    fun executeIfAllowed(now: ZonedDateTime, config: ChimeConfig): String {
        if (!ScheduleEvaluator.shouldChimeNow(now, config)) {
            return "当前不在报时时段或已静音"
        }
        val sleep = sleepGate.shouldSuppress(config)
        if (sleep.suppressed) {
            return "已跳过：${sleep.reason}"
        }
        val presence = bandPresenceProvider.checkPresence(config)
        return if (presence.connected && presence.worn != false) {
            bandOutput.trigger(now.hour, config, isTest = false)
            if (config.vibratePhoneWithBand) {
                phoneOutput.trigger(now.hour, config, isTest = false)
                "已通知手环，手机也同步短振（${presence.label}）"
            } else {
                "已通知手环（${presence.label}）"
            }
        } else if (config.fallbackToPhone) {
            phoneOutput.trigger(now.hour, config, isTest = false)
            "已走手机短振三下（${presence.label}）"
        } else {
            "未报时（${presence.label}，且已关闭手机兜底）"
        }
    }

    fun testBand(hour: Int, config: ChimeConfig) {
        bandOutput.trigger(hour, config, isTest = true)
    }

    fun testBandBurst3(hour: Int, config: ChimeConfig) {
        val burst = bandOutput as? NotificationBurstOutput
        if (burst != null) {
            burst.triggerBurst3(hour, config, isTest = true)
        } else {
            bandOutput.trigger(hour, config, isTest = true)
        }
    }

    fun testPhone(hour: Int, config: ChimeConfig) {
        phoneOutput.trigger(hour, config, isTest = true)
    }
}
