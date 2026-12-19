package com.digitalcompanion.bandchime.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.digitalcompanion.bandchime.core.ScheduleEvaluator
import com.digitalcompanion.bandchime.model.ChimeConfig
import java.time.ZonedDateTime

/**
 * 仅预约「下一次」有效整点，不常驻轮询。
 */
object ChimeScheduler {
    const val ACTION_CHIME = "com.digitalcompanion.bandchime.ACTION_CHIME"
    const val EXTRA_HOUR = "extra_hour"

    fun reschedule(context: Context, config: ChimeConfig): ZonedDateTime? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancel(context, alarmManager)

        val next = ScheduleEvaluator.nextChimeTime(ZonedDateTime.now(), config) ?: return null
        val intent = Intent(context, ChimeReceiver::class.java).apply {
            action = ACTION_CHIME
            putExtra(EXTRA_HOUR, next.hour)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAt = next.toInstant().toEpochMilli()
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
        return next
    }

    private fun cancel(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, ChimeReceiver::class.java).apply {
            action = ACTION_CHIME
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
        }
    }

    private const val REQUEST_CODE = 10001
}
