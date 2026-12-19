package com.digitalcompanion.bandchime.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.digitalcompanion.bandchime.R
import com.digitalcompanion.bandchime.core.ChimeOutput
import com.digitalcompanion.bandchime.model.BandNotifyMode
import com.digitalcompanion.bandchime.model.ChimeConfig

/**
 * V1 手环通知输出：发通知给系统，由官方「小米运动健康」转发到小米手环 10。
 * - SINGLE：单条通知（配合官方自定义三下振动）
 * - BURST_3：连发 3 条短间隔通知（官方不支持自定义按 App 振动时的兼容方案）
 */
class NotificationBurstOutput(private val context: Context) : ChimeOutput {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override fun trigger(hour: Int, config: ChimeConfig, isTest: Boolean) {
        if (!canPostNotifications()) return
        ensureChannel()

        val label = if (isTest) "测试报时" else "整点报时"
        val body = if (isTest) "手环通知测试" else "现在是 %02d:00".format(hour)

        when (config.bandNotifyMode) {
            BandNotifyMode.SINGLE -> postOnce(label, body, nextNotificationId())
            BandNotifyMode.BURST_3 -> sendBurst(label, body, config.burstIntervalMs)
        }
    }

    fun triggerBurst3(hour: Int, config: ChimeConfig, isTest: Boolean) {
        if (!canPostNotifications()) return
        ensureChannel()
        val label = if (isTest) "测试报时" else "整点报时"
        val body = if (isTest) "手环 3 振测试" else "现在是 %02d:00".format(hour)
        sendBurst(label, body, config.burstIntervalMs)
    }

    private fun sendBurst(label: String, body: String, intervalMs: Long) {
        val interval = intervalMs.coerceIn(1000L, 4000L)
        val handler = Handler(Looper.getMainLooper())
        val baseId = nextNotificationId()
        for (i in 0 until 3) {
            val id = baseId + i
            handler.postDelayed(
                { postOnce(label, "$body (${i + 1}/3)", id) },
                200L + i * interval
            )
        }
    }

    private fun postOnce(title: String, text: String, id: Int) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(15_000L)
            .build()
        notificationManager.notify(id, notification)
    }

    private fun nextNotificationId(): Int {
        return (((System.currentTimeMillis() / 100L) % 1_000_000L).toInt() * 10) + 10000
    }

    private fun ensureChannel() {
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_chime_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_chime_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 80)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        const val CHANNEL_ID = "band_chime_hourly_v2"
        private const val BASE_NOTIFICATION_ID = 10010
    }
}
