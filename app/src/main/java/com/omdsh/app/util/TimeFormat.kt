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
