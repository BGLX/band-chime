package com.digitalcompanion.bandchime.data

import android.content.Context
import com.digitalcompanion.bandchime.model.BandNotifyMode
import com.digitalcompanion.bandchime.model.ChimeConfig
import com.digitalcompanion.bandchime.model.DayTypeOverride
import org.json.JSONObject

/**
 * 纯本地配置持久化（SharedPreferences），不联网、不上传。
 */
class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ChimeConfig {
        val default = ChimeConfig()
        val workdayRaw = prefs.getStringSet(KEY_WORKDAY_HOURS, null)
        val restdayRaw = prefs.getStringSet(KEY_RESTDAY_HOURS, null)

        val notifyModeName = prefs.getString(KEY_BAND_NOTIFY_MODE, default.bandNotifyMode.name)
        val notifyMode = runCatching { BandNotifyMode.valueOf(notifyModeName ?: "") }
            .getOrDefault(default.bandNotifyMode)

        val overrideTypeName = prefs.getString(KEY_DAY_OVERRIDE_TYPE, DayTypeOverride.NONE.name)
        val overrideType = runCatching { DayTypeOverride.valueOf(overrideTypeName ?: "") }
            .getOrDefault(DayTypeOverride.NONE)

        return ChimeConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, default.enabled),
            workdayHours = workdayRaw?.mapNotNull { it.toIntOrNull() }?.filter { it in 0..23 }?.toSet()
                ?: default.workdayHours,
            restdayHours = restdayRaw?.mapNotNull { it.toIntOrNull() }?.filter { it in 0..23 }?.toSet()
                ?: default.restdayHours,
            respectDnd = prefs.getBoolean(KEY_RESPECT_DND, default.respectDnd),
            fallbackToPhone = prefs.getBoolean(KEY_FALLBACK_PHONE, default.fallbackToPhone),
            vibratePhoneWithBand = prefs.getBoolean(KEY_VIBRATE_PHONE_WITH_BAND, default.vibratePhoneWithBand),
            bandNameKeywords = prefs.getString(KEY_BAND_KEYWORDS, default.bandNameKeywords)
                ?: default.bandNameKeywords,
            bandNotifyMode = notifyMode,
            burstIntervalMs = prefs.getLong(KEY_BURST_INTERVAL_MS, default.burstIntervalMs),
            muteDate = prefs.getString(KEY_MUTE_DATE, "") ?: "",
            dayOverrideDate = prefs.getString(KEY_DAY_OVERRIDE_DATE, "") ?: "",
            dayOverrideType = overrideType,
            calendarOverrides = decodeCalendarOverrides(prefs.getString(KEY_CALENDAR_OVERRIDES, "{}")),
            enableHrSleepGate = prefs.getBoolean(KEY_ENABLE_HR_SLEEP_GATE, default.enableHrSleepGate),
            hrSleepThresholdBpm = prefs.getInt(KEY_HR_SLEEP_THRESHOLD, default.hrSleepThresholdBpm)
        )
    }

    fun save(config: ChimeConfig) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putStringSet(KEY_WORKDAY_HOURS, config.workdayHours.map { it.toString() }.toSet())
            .putStringSet(KEY_RESTDAY_HOURS, config.restdayHours.map { it.toString() }.toSet())
            .putBoolean(KEY_RESPECT_DND, config.respectDnd)
            .putBoolean(KEY_FALLBACK_PHONE, config.fallbackToPhone)
            .putBoolean(KEY_VIBRATE_PHONE_WITH_BAND, config.vibratePhoneWithBand)
            .putString(KEY_BAND_KEYWORDS, config.bandNameKeywords)
            .putString(KEY_BAND_NOTIFY_MODE, config.bandNotifyMode.name)
            .putLong(KEY_BURST_INTERVAL_MS, config.burstIntervalMs)
            .putString(KEY_MUTE_DATE, config.muteDate)
            .putString(KEY_DAY_OVERRIDE_DATE, config.dayOverrideDate)
            .putString(KEY_DAY_OVERRIDE_TYPE, config.dayOverrideType.name)
            .putString(KEY_CALENDAR_OVERRIDES, encodeCalendarOverrides(config.calendarOverrides))
            .putBoolean(KEY_ENABLE_HR_SLEEP_GATE, config.enableHrSleepGate)
            .putInt(KEY_HR_SLEEP_THRESHOLD, config.hrSleepThresholdBpm)
            .apply()
    }

    private fun encodeCalendarOverrides(map: Map<String, Boolean>): String {
        val obj = JSONObject()
        map.forEach { (date, isWorkday) -> obj.put(date, isWorkday) }
        return obj.toString()
    }

    private fun decodeCalendarOverrides(raw: String?): Map<String, Boolean> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                out[key] = obj.getBoolean(key)
            }
            out
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val PREFS_NAME = "band_chime_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WORKDAY_HOURS = "workday_hours"
        private const val KEY_RESTDAY_HOURS = "restday_hours"
        private const val KEY_RESPECT_DND = "respect_dnd"
        private const val KEY_FALLBACK_PHONE = "fallback_phone"
        private const val KEY_VIBRATE_PHONE_WITH_BAND = "vibrate_phone_with_band"
        private const val KEY_BAND_KEYWORDS = "band_keywords"
        private const val KEY_BAND_NOTIFY_MODE = "band_notify_mode"
        private const val KEY_BURST_INTERVAL_MS = "burst_interval_ms"
        private const val KEY_MUTE_DATE = "mute_date"
        private const val KEY_DAY_OVERRIDE_DATE = "day_override_date"
        private const val KEY_DAY_OVERRIDE_TYPE = "day_override_type"
        private const val KEY_CALENDAR_OVERRIDES = "calendar_overrides"
        private const val KEY_ENABLE_HR_SLEEP_GATE = "enable_hr_sleep_gate"
        private const val KEY_HR_SLEEP_THRESHOLD = "hr_sleep_threshold"
    }
}
