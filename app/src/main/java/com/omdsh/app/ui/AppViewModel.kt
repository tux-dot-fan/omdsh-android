package com.omdsh.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.SessionStore
import com.omdsh.app.data.model.SiteConfig
import com.omdsh.app.data.model.UserDetail
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 全局状态：登录态、当前用户、站点配置。
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    val container: AppContainer = AppContainer(app)

    val session: SessionStore = container.session
    val api = container.api

    private val _currentUser = MutableStateFlow<UserDetail?>(null)
    val currentUser: StateFlow<UserDetail?> = _currentUser.asStateFlow()

    private val _siteConfig = MutableStateFlow(SiteConfig())
    val siteConfig: StateFlow<SiteConfig> = _siteConfig.asStateFlow()

    init {
        viewModelScope.launch {
            // 拉站点配置（Turnstile 开关、favicon 等，§7.3 / T10.6）
            when (val r = api.config()) {
                is ApiResult.Success -> _siteConfig.value = r.data
                is ApiResult.Error -> Unit
            }
            if (session.isLoggedIn.value) refreshProfile()
        }
    }

    /** 刷新当前用户信息。 */
    fun refreshProfile() {
        viewModelScope.launch {
            when (val r = api.profile()) {
                is ApiResult.Success -> _currentUser.value = r.data
                is ApiResult.Error -> {
                    // 401 → 清 token 跳登录（§7.2 / T2.5）
                    if (r.httpCode == 401) {
                        session.clear()
                        _currentUser.value = null
                    }
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            session.clear()
            _currentUser.value = null
        }
    }
}
