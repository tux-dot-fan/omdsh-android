package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.model.InviteCode
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 设置页（规格 T7.5 / T7.6）。
 *
 * ⚠️ saveSettings 传 password 会让服务端签发新 token，旧登录态立刻失效，
 * 所以保存成功后必须清本地凭证并跳回登录页（§7.2）。
 */
data class SettingsUiState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val email: String = "",
    val headImg: String = "",
    val signature: String = "",
    val password: String = "",
    val inviteEnabled: Boolean = false,
    val inviteCodes: List<InviteCode> = emptyList(),
    /** 保存密码后需要重新登录 */
    val needRelogin: Boolean = false,
)

class SettingsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            when (val r = container.api.profile()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        email = r.data.email,
                        headImg = r.data.headImg.orEmpty(),
                        signature = r.data.signature.orEmpty(),
                    )
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun setEmail(v: String) = _state.update { it.copy(email = v) }
    fun setHeadImg(v: String) = _state.update { it.copy(headImg = v) }
    fun setSignature(v: String) = _state.update { it.copy(signature = v) }
    fun setPassword(v: String) = _state.update { it.copy(password = v) }
    fun clearError() = _state.update { it.copy(error = null, info = null) }

    fun save() {
        val s = _state.value
        if (s.password.isNotEmpty() && s.password.length < 6) {
            _state.update { it.copy(error = "密码至少 6 位") }
            return
        }
        _state.update { it.copy(saving = true, error = null, info = null) }
        viewModelScope.launch {
            val r = container.api.saveSettings(
                email = s.email.takeIf { it.isNotBlank() },
                headImg = s.headImg.takeIf { it.isNotBlank() },
                signature = s.signature,
                password = s.password.takeIf { it.isNotBlank() },
            )
            when (r) {
                is ApiResult.Success -> {
                    val changedPwd = s.password.isNotBlank()
                    if (changedPwd) {
                        // 服务端换了 token，本地凭证作废 → 需要重新登录
                        container.session.clear()
                        _state.update {
                            it.copy(saving = false, info = "密码已修改，请重新登录", needRelogin = true)
                        }
                    } else {
                        _state.update { it.copy(saving = false, info = "保存成功") }
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(saving = false, error = r.message) }
            }
        }
    }

    /** T7.6 邀请码（可选功能，服务端未开启时返回错误消息）。 */
    fun loadInviteCodes() {
        _state.update { it.copy(inviteEnabled = true) }
        viewModelScope.launch {
            when (val r = container.api.inviteCodeList()) {
                is ApiResult.Success -> _state.update { it.copy(inviteCodes = r.data) }
                is ApiResult.Error -> _state.update { it.copy(error = r.message) }
            }
        }
    }

    fun createInviteCode() {
        viewModelScope.launch {
            when (val r = container.api.createInviteCode()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(info = "邀请码已生成") }
                    loadInviteCodes()
                }
                is ApiResult.Error -> _state.update { it.copy(error = r.message) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { SettingsViewModel(container) }
            }
    }
}
