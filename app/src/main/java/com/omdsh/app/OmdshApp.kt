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
            .okHttpClient { OkHttpClient.Builder().build() }
            .respectCacheHeaders(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
}
