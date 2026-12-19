package com.digitalcompanion.bandchime.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.digitalcompanion.bandchime.data.ConfigStore
import java.time.ZonedDateTime

/**
 * 接收整点闹钟与系统时间/开机广播，执行本次判断后立刻预约下一次整点。
 */
class ChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = ConfigStore(context)
        val config = store.load()

        when (intent.action) {
            ChimeScheduler.ACTION_CHIME -> {
                ChimeExecutor(context).executeIfAllowed(ZonedDateTime.now(), config)
                ChimeScheduler.reschedule(context, config)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
                ChimeScheduler.reschedule(context, config)
            }
        }
    }
}
