package com.omdsh.app.util

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 时间格式化（规格 §7.6）。
 *
 * 服务端所有时间是 ISO8601 UTC 字符串，例如 2026-12-04T17:53:47.075Z。
 * 客户端转本地时区后显示相对时间（"3分钟前"）。
 * minSdk 24 需要 desugaring（已在 build.gradle.kts 开启）。
 */
object TimeFormat {

    private val dayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())

    /** 相对时间：3分钟前 / 2小时前 / 昨天 / 2026-12-04。 */
    fun relative(iso: String?): String {
        val instant = parse(iso) ?: return ""
        val now = Instant.now()
        val dur = Duration.between(instant, now)
        val seconds = dur.seconds
        return when {
            seconds < 0 -> absolute(iso)
            seconds < 60 -> "刚刚"
            seconds < 3600 -> "${seconds / 60}分钟前"
            seconds < 86400 -> "${seconds / 3600}小时前"
            seconds < 172800 -> "昨天"
            seconds < 2592000 -> "${seconds / 86400}天前"
            else -> absolute(iso)
        }
    }

    /**
     * 列表用的紧凑时间（规格 §7.6）。
     *
     * 列表元数据行空间有限，绝对时间写成 "2026-09-22 10:38" 会太长，
     * 导致元数据换行。这里超过 30 天只显示 "09-22"，跨年才带年份。
     */
    fun short(iso: String?): String {
        val instant = parse(iso) ?: return ""
        val now = Instant.now()
        val seconds = Duration.between(instant, now).seconds
        if (seconds < 0) return compact(instant)
        return when {
            seconds < 60 -> "刚刚"
            seconds < 3600 -> "${seconds / 60}分钟前"
            seconds < 86400 -> "${seconds / 3600}小时前"
            seconds < 172800 -> "昨天"
            seconds < 2592000 -> "${seconds / 86400}天前"
            else -> compact(instant)
        }
    }

    private val compactFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MM-dd", Locale.getDefault())
    private val compactYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())

    private fun compact(instant: Instant): String {
        // 注意：Instant 不支持 MonthOfYear/DayOfMonth 字段，必须先转成 ZonedDateTime
        val zoned = instant.atZone(ZoneId.systemDefault())
        return if (zoned.year == java.time.LocalDate.now().year) {
            compactFormatter.format(zoned)
        } else {
            compactYearFormatter.format(zoned)
        }
    }

    /** 绝对时间：2026-12-04 15:53。 */
    fun absolute(iso: String?): String {
        val instant = parse(iso) ?: return ""
        return dayFormatter.format(instant.atZone(ZoneId.systemDefault()))
    }

    private fun parse(iso: String?): Instant? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso) }.getOrElse {
            runCatching {
                java.time.OffsetDateTime.parse(iso).toInstant()
            }.getOrNull()
        }
    }
}
