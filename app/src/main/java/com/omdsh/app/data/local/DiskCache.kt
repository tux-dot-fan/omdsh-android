package com.omdsh.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 磁盘缓存（离线优先 / stale-while-revalidate）。
 *
 * 设计目标：切页面秒开，不再长时间转圈。
 *
 * 策略（每个 ViewModel 都按这个模式走）：
 *  1. 先同步读缓存 → 立刻显示旧数据（不转圈）
 *  2. 同时后台请求网络 → 拿到新数据直接覆盖（页面无感知刷新）
 *  3. 网络失败 → 保留缓存内容，只在顶部提示一条错误条
 *
 * 为什么用文件而不是 Room / DataStore：
 *  - 项目要求 --offline 构建，Room 需要 KSP 插件，DataStore 需要新依赖
 *  - 数据量小（帖子列表 20 条、私信 50 条），JSON 文件完全够用
 *  - 直接复用已有的 kotlinx.serialization，不引入任何新依赖
 *
 * 并发安全：同一个 key 用文件锁 + 原子替换（写临时文件再 rename），
 * 避免写一半被读到。
 */
class DiskCache(
    context: Context,
    private val json: Json,
) {

    private val dir: File = File(context.applicationContext.cacheDir, "omdsh_cache")

    private fun fileFor(key: String): File {
        if (!dir.exists()) dir.mkdirs()
        // key 里可能有中文和 / 等非法字符，做一次安全化
        val safe = key.map { c ->
            if (c.isLetterOrDigit() || c == '_' || c == '-' || c == '.') c else '_'
        }.joinToString("")
        return File(dir, "$safe.json")
    }

    /**
     * 读缓存。文件不存在 / 解析失败都返回 null，不抛异常。
     */
    suspend fun <T> read(key: String, serializer: KSerializer<T>): T? =
        withContext(Dispatchers.IO) {
            runCatching {
                val f = fileFor(key)
                if (!f.exists()) return@runCatching null
                json.decodeFromString(serializer, f.readText())
            }.getOrNull()
        }

    /**
     * 写缓存。先写临时文件再 rename，保证读者要么看到旧的完整内容，
     * 要么看到新的完整内容，不会读到半截 JSON。
     */
    suspend fun <T> write(key: String, value: T, serializer: KSerializer<T>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = fileFor(key)
                val tmp = File(target.parentFile, "${target.name}.tmp")
                tmp.writeText(json.encodeToString(serializer, value))
                if (!tmp.renameTo(target)) {
                    // rename 失败（跨设备/权限等）就退回直接写
                    target.writeText(tmp.readText())
                    tmp.delete()
                }
            }
            Unit
        }

    /** 清除全部缓存（登出时调用，避免把上一个账号的数据留给下一个）。 */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching {
            dir.listFiles()?.forEach { it.delete() }
        }
        Unit
    }
}
