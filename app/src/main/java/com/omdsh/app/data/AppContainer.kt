package com.omdsh.app.data

import android.content.Context
import com.omdsh.app.data.local.CachedLoader
import com.omdsh.app.data.local.DiskCache
import com.omdsh.app.data.remote.ApiClient
import com.omdsh.app.data.remote.OmdshApi
import com.omdsh.app.data.remote.UserSearchService

/**
 * 轻量依赖容器。避免引入 Hilt（规格未要求），全局单例即可。
 */
class AppContainer(context: Context) {
    val session: SessionStore = SessionStore(context.applicationContext)
    // 复用 Application 的共享 OkHttpClient（共享连接池，减少 TLS 握手）
    val apiClient: ApiClient = ApiClient(
        session = session,
        sharedClient = (context.applicationContext as? com.omdsh.app.OmdshApp)?.sharedHttpClient,
    )
    val api: OmdshApi = OmdshApi(apiClient)
    /** 用户候选搜索（@提及 / 私信选人）。服务端无搜索接口，这里做客户端聚合。 */
    val userSearch: UserSearchService = UserSearchService(api)

    /**
     * 磁盘缓存（离线优先）。
     *
     * 网络不好时切页面不用一直转圈：先吐缓存秒出，再后台刷新覆盖。
     */
    val diskCache: DiskCache = DiskCache(context.applicationContext, apiClient.json)

    /** 缓存优先加载器。 */
    val cachedLoader: CachedLoader = CachedLoader(diskCache)
}
