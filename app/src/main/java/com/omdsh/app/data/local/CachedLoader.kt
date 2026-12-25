package com.omdsh.app.data.local

import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * 缓存条目的状态包装。带时间戳，用于判断缓存新鲜度。
 */
@Serializable
data class CacheEntry<T>(
    val value: T,
    /** 缓存写入时刻（毫秒）。 */
    val savedAt: Long = 0L,
)

/**
 * 一次「缓存优先」加载的状态。
 *
 * - [Loading]  没有缓存可用，正在首次拉网络（显示进度条）
 * - [Data]     已经有内容了（fromCache=true 表示先显示旧数据，之后会被新数据覆盖）
 * - [Error]    网络失败且没有缓存可用
 */
sealed class LoadState<out T> {
    data object Loading : LoadState<Nothing>()
    data class Data<T>(val value: T, val fromCache: Boolean = false) : LoadState<T>()
    data class Error(val message: String) : LoadState<Nothing>()
}

/**
 * stale-while-revalidate 加载器。
 *
 * 网络不好的时候，这是最有效的体验优化：
 *  1. 先吐缓存 → UI 立刻有内容，不转圈
 *  2. 再吐网络结果 → UI 无感知刷新成最新数据
 *  3. 网络失败 → 只在有缓存时降级为「保留旧数据 + 顶部错误提示」
 */
class CachedLoader(private val cache: DiskCache) {

    /**
     * @param key 缓存 key
     * @param serializer 值的序列化器
     * @param fetch 网络请求
     */
    fun <T> load(
        key: String,
        serializer: KSerializer<T>,
        fetch: suspend () -> ApiResult<T>,
    ): Flow<LoadState<T>> = flow {
        // 0) 先发 Loading。UI 收到它时如果手上有内容就不转圈。
        emit(LoadState.Loading)

        // 1) 读缓存 —— 有就立刻吐出来，页面秒开
        val cached = cache.read(key, CacheEntry.serializer(serializer))
        if (cached != null) {
            emit(LoadState.Data(cached.value, fromCache = true))
        }

        // 2) 拉网络 —— 拿到新数据直接覆盖（页面无感知刷新）
        when (val r = fetch()) {
            is ApiResult.Success -> {
                // 写缓存（失败不影响主流程）
                cache.write(
                    key,
                    CacheEntry(r.data, System.currentTimeMillis()),
                    CacheEntry.serializer(serializer),
                )
                emit(LoadState.Data(r.data, fromCache = false))
            }
            is ApiResult.Error -> {
                // 3) 网络失败：把错误抛给上层，由上层决定是「保留旧数据」还是「显示错误页」
                emit(LoadState.Error(r.message))
            }
        }
    }

    /**
     * 强制走网络（跳过缓存读取）。
     *
     * 用于「用户手动点刷新」：用户明确要求最新数据，
     * 这时先吐旧缓存再静默覆盖会让刷新看起来「什么都没发生」。
     * 这里直接拉网络，拿到结果后照常写回缓存。
     */
    fun <T> loadFresh(
        key: String,
        serializer: KSerializer<T>,
        fetch: suspend () -> ApiResult<T>,
    ): Flow<LoadState<T>> = flow {
        emit(LoadState.Loading)
        when (val r = fetch()) {
            is ApiResult.Success -> {
                cache.write(
                    key,
                    CacheEntry(r.data, System.currentTimeMillis()),
                    CacheEntry.serializer(serializer),
                )
                emit(LoadState.Data(r.data, fromCache = false))
            }
            is ApiResult.Error -> emit(LoadState.Error(r.message))
        }
    }

    /** List 版本的便捷重载。 */
    fun <T> loadList(
        key: String,
        serializer: KSerializer<T>,
        fetch: suspend () -> ApiResult<List<T>>,
    ): Flow<LoadState<List<T>>> =
        load(key, ListSerializer(serializer), fetch)
}
