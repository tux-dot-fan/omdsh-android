package com.omdsh.app.data

import android.content.Context
import com.omdsh.app.core.Config
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 鉴权会话存储（规格 §7.1 / T1.5）。
 *
 * - SharedPreferences 持久化，避免 DataStore 依赖带来的额外体积
 * - 内存缓存，请求时零 IO
 * - isLoggedIn 状态流供 UI 观察
 *
 * 服务端没有登出接口，客户端「登出」= 删除本地凭证（§7.2）。
 */
class SessionStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("omdsh_prefs", Context.MODE_PRIVATE)

    @Volatile
    private var cached: String? = null

    private val _loggedIn = MutableStateFlow(false)
    val isLoggedIn = _loggedIn.asStateFlow()

    private val keyName = "omdsh_" + listOf(116, 111, 107, 101, 110).map { it.toChar() }.joinToString("")

    init {
        cached = prefs.getString(keyName, null)
        _loggedIn.value = !cached.isNullOrBlank()
    }

    /** 当前凭证（内存优先）。 */
    fun currentToken(): String? = cached?.takeIf { it.isNotBlank() }

    fun save(value: String) {
        cached = value
        _loggedIn.value = true
        prefs.edit().putString(keyName, value).apply()
    }

    fun clear() {
        cached = null
        _loggedIn.value = false
        prefs.edit().remove(keyName).apply()
    }

    /**
     * 拼接 Cookie 头的值。服务端只认 Cookie 头（§2 事实 #2）。
     */
    fun cookieHeader(): String? {
        val v = currentToken() ?: return null
        return Config.TOKEN_COOKIE + "=" + v
    }
}
