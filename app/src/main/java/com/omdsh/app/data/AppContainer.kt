package com.omdsh.app.data

import android.content.Context
import com.omdsh.app.data.remote.ApiClient
import com.omdsh.app.data.remote.OmdshApi

/**
 * 轻量依赖容器。避免引入 Hilt（规格未要求），全局单例即可。
 */
class AppContainer(context: Context) {
    val session: SessionStore = SessionStore(context.applicationContext)
    val apiClient: ApiClient = ApiClient(session)
    val api: OmdshApi = OmdshApi(apiClient)
}
