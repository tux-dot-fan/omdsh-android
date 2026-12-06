package com.omdsh.app.data

import android.content.Context
import com.omdsh.app.data.remote.ApiClient
import com.omdsh.app.data.remote.OmdshApi
import com.omdsh.app.data.remote.UserSearchService

/**
 * 轻量依赖容器。避免引入 Hilt（规格未要求），全局单例即可。
 */
class AppContainer(context: Context) {
    val session: SessionStore = SessionStore(context.applicationContext)
    val apiClient: ApiClient = ApiClient(session)
    val api: OmdshApi = OmdshApi(apiClient)
    /** 用户候选搜索（@提及 / 私信选人）。服务端无搜索接口，这里做客户端聚合。 */
    val userSearch: UserSearchService = UserSearchService(api)
}
