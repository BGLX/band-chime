package com.digitalcompanion.bandchime.core

/**
 * 内置中国大陆法定节假日及调休上班表（离线可用，无需读取手机日历权限）。
 * - 2026 年依据：《国务院办公厅关于2026年部分节假日安排的通知》（国办发明电〔2025〕7号）
 * - 2027 年依据：《国务院办公厅关于2027年部分节假日安排的通知》（国办发明电〔2026〕10号）
 */
object ChinaHolidayCalendar {

    /**
     * 放假日期集合（即使是周一至周五也按非工作日处理）。
     */
    val holidays: Set<String> = buildSet {
        // 2026 元旦：1月1日-3日
        addRange("2026-01-01", "2026-01-03")
        // 2026 春节：2月15日-23日
        addRange("2026-02-15", "2026-02-23")
        // 2026 清明：4月4日-6日
        addRange("2026-04-04", "2026-04-06")
        // 2026 劳动节：5月1日-5日
        addRange("2026-05-01", "2026-05-05")
        // 2026 端午：6月19日-21日
        addRange("2026-06-19", "2026-06-21")
        // 2026 中秋：9月25日-27日
        addRange("2026-09-25", "2026-09-27")
        // 2026 国庆：10月1日-7日
        addRange("2026-10-01", "2026-10-07")

        // 2027 元旦：1月1日-3日
        addRange("2027-01-01", "2027-01-03")
        // 2027 春节：2月5日-13日
        addRange("2027-02-05", "2027-02-13")
        // 2027 清明：4月3日-5日
        addRange("2027-04-03", "2027-04-05")
        // 2027 劳动节：5月1日-5日
        addRange("2027-05-01", "2027-05-05")
        // 2027 端午：6月9日
        add("2027-06-09")
        // 2027 中秋：9月15日
        add("2027-09-15")
        // 2027 国庆：10月1日-7日
        addRange("2027-10-01", "2027-10-07")
    }

    /**
     * 调休上班日期集合（即使是周六周日也按工作日处理）。
     */
    val makeupWorkdays: Set<String> = setOf(
        // 2026
        "2026-01-04", // 元旦调休
        "2026-02-14", // 春节调休
        "2026-02-28", // 春节调休
        "2026-05-09", // 劳动节调休
        "2026-09-20", // 国庆调休
        "2026-10-10", // 国庆调休

        // 2027
        "2027-01-31", // 春节调休
        "2027-02-14", // 春节调休
        "2027-05-08", // 劳动节调休
        "2027-09-26", // 国庆调休
        "2027-10-09"  // 国庆调休
    )

    /**
     * 返回 true=调休上班日，false=法定放假日，null=非特殊日期（按正常周一至周五判定）。
     */
    fun lookup(dateStr: String): Boolean? {
        return when {
            dateStr in makeupWorkdays -> true
            dateStr in holidays -> false
            else -> null
        }
    }

    private fun MutableSet<String>.addRange(start: String, end: String) {
        val s = java.time.LocalDate.parse(start)
        val e = java.time.LocalDate.parse(end)
        var d = s
        while (!d.isAfter(e)) {
            add(d.toString())
            d = d.plusDays(1)
        }
    }
}
