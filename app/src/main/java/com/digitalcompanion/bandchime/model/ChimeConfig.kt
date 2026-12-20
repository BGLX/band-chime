package com.digitalcompanion.bandchime.model

/**
 * 覆盖指定日期的判定类型，预留给法定节假日/调休表或「今天按休息日/工作日算」。
 */
enum class DayTypeOverride {
    NONE,
    FORCE_WORKDAY,
    FORCE_RESTDAY
}

/**
 * 通知转发到手环时的发送模式。
 * - SINGLE：单条通知（配合官方小米运动健康自定义三下振动使用）
 * - BURST_3：连发 3 条短间隔通知（官方不支持自定义振动时的兼容写法）
 */
enum class BandNotifyMode {
    SINGLE,
    BURST_3
}

/**
 * 应用全部配置（纯本地存储）。
 */
data class ChimeConfig(
    val enabled: Boolean = true,
    /** 工作日允许报时的整点（0..23，含首尾）。默认：9-11、14-21 共 11 次。 */
    val workdayHours: Set<Int> = setOf(9, 10, 11, 14, 15, 16, 17, 18, 19, 20, 21),
    /** 非工作日允许报时的整点（0..23，含首尾）。默认：17-22 共 6 次。 */
    val restdayHours: Set<Int> = setOf(17, 18, 19, 20, 21, 22),
    /** 是否在手机处于勿扰/睡眠模式时跳过报时。 */
    val respectDnd: Boolean = true,
    /** 是否允许离线（手环未连接）时用手机振动三下兜底。 */
    val fallbackToPhone: Boolean = true,
    /** 戴着（连着）手环报时时，手机是否也同步振动 9 下。 */
    val vibratePhoneWithBand: Boolean = true,
    /** 手环蓝牙设备名匹配关键词（忽略大小写，逗号分隔多个）。 */
    val bandNameKeywords: String = "Xiaomi Smart Band 10,Mi Band 10,小米手环 10,Xiaomi Band",
    /** 手环通知模式。 */
    val bandNotifyMode: BandNotifyMode = BandNotifyMode.SINGLE,
    /** 连发 3 条通知时的间隔（毫秒）。 */
    val burstIntervalMs: Long = 1800L,
    /** 今日临时静音日期（ISO 格式 YYYY-MM-DD，空字符串表示无）。 */
    val muteDate: String = "",
    /** 今日类型强制覆盖的日期（ISO 格式 YYYY-MM-DD）。 */
    val dayOverrideDate: String = "",
    val dayOverrideType: DayTypeOverride = DayTypeOverride.NONE,
    /** 二期预留：年度法定节假日/调休覆盖表（key: YYYY-MM-DD, value: true=工作日, false=休息日）。 */
    val calendarOverrides: Map<String, Boolean> = emptyMap(),
    /** 二期预留：是否启用心率+静止补充睡眠判断（V1 仅存开关，不开启采样）。 */
    val enableHrSleepGate: Boolean = false,
    /** 二期预留：个人静息睡眠参考心率阈值。 */
    val hrSleepThresholdBpm: Int = 55
)
