package com.omdsh.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import okhttp3.OkHttpClient

/**
 * 全局 Coil ImageLoader（性能）。
 *
 * 列表里每行都有头像，默认 Coil 会解码原图尺寸再缩放，
 * 40dp 的头像解码一张 1024px 的图在低端机上直接掉帧。
 * 这里做三件事：
 *  1. 内存缓存开到 App 可用内存的 1/4
 *  2. 磁盘缓存 64MB，复用头像 identicon
 *  3. 复用 App 的 OkHttp 连接池
 */
class OmdshApp : Application(), ImageLoaderFactory {

    /**
     * 全局共享的 OkHttpClient（性能）。
     *
     * 之前 ApiClient 和 Coil 各自 new 了一个 OkHttpClient，
     * 两套连接池 = 两套 TLS 握手 + 两套 socket。
     * 现在共用同一个实例，冷启动少一半握手开销，
     * 而且 HTTP/2 连接复用率明显更高。
     */
    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            // 连接池保留 5 分钟，空闲连接不立刻释放
            .connectionPool(
                okhttp3.ConnectionPool(
                    maxIdleConnections = 8,
                    keepAliveDuration = 5,
                    timeUnit = java.util.concurrent.TimeUnit.MINUTES,
                ),
            )
            .retryOnConnectionFailure(true)
            // 图片请求也带 UA（和 API 一致），避免 Cloudflare 对缺 UA 的请求返回 403
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", com.omdsh.app.core.Config.USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            // 复用全局 OkHttp：共享连接池，避免图片请求再握手一次
            .okHttpClient { sharedHttpClient }
            .respectCacheHeaders(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
}
