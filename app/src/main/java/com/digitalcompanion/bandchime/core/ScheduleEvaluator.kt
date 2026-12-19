package com.digitalcompanion.bandchime.core

import com.digitalcompanion.bandchime.model.ChimeConfig
import com.digitalcompanion.bandchime.model.DayTypeOverride
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 纯 Kotlin 调度计算器：不依赖 Android API，方便后续单独跑单元测试。
 */
object ScheduleEvaluator {

    fun isWorkday(date: LocalDate, config: ChimeConfig): Boolean {
        val dateStr = date.toString()
        if (config.dayOverrideDate == dateStr) {
            when (config.dayOverrideType) {
                DayTypeOverride.FORCE_WORKDAY -> return true
                DayTypeOverride.FORCE_RESTDAY -> return false
                DayTypeOverride.NONE -> Unit
            }
        }
        config.calendarOverrides[dateStr]?.let { return it }
        ChinaHolidayCalendar.lookup(dateStr)?.let { return it }
        return date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    fun isMutedOn(date: LocalDate, config: ChimeConfig): Boolean {
        return config.muteDate == date.toString()
    }

    fun allowedHoursFor(date: LocalDate, config: ChimeConfig): Set<Int> {
        return if (isWorkday(date, config)) config.workdayHours else config.restdayHours
    }

    fun shouldChimeNow(now: ZonedDateTime, config: ChimeConfig): Boolean {
        if (!config.enabled) return false
        val date = now.toLocalDate()
        if (isMutedOn(date, config)) return false
        return now.hour in allowedHoursFor(date, config)
    }

    /**
     * 计算从 [after] 之后的下一次有效整点。若全部时段为空，返回 null。
     */
    fun nextChimeTime(
        after: ZonedDateTime,
        config: ChimeConfig,
        zoneId: ZoneId = after.zone
    ): ZonedDateTime? {
        if (!config.enabled) return null
        if (config.workdayHours.isEmpty() && config.restdayHours.isEmpty()) return null

        var candidate = after
            .withZoneSameInstant(zoneId)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
            .plusHours(1)

        // 最多向前找 14 天，覆盖极端空配置或连续静音情况
        val maxSteps = 24 * 14
        repeat(maxSteps) {
            val date = candidate.toLocalDate()
            if (!isMutedOn(date, config) && candidate.hour in allowedHoursFor(date, config)) {
                return candidate
            }
            candidate = candidate.plusHours(1)
        }
        return null
    }
}
