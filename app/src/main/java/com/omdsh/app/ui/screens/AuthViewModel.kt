package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 登录 / 注册 / 找回密码状态（规格 T2）。
 */
data class AuthUiState(
    val loading: Boolean = false,
    val sendingCode: Boolean = false,
    val loggedIn: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val codeCountdown: Int = 0,
    /** 服务端 config.invite=true 时注册需要邀请码 */
    val inviteRequired: Boolean = false,
)

class AuthViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var emailCodeKey: String = ""

    init {
        // 拉站点配置，确认是否需要邀请码、是否强制邮箱验证码
        viewModelScope.launch {
            when (val r = container.api.config()) {
                is ApiResult.Success -> _state.update {
                    it.copy(inviteRequired = r.data.invite)
                }
                is ApiResult.Error -> Unit // 配置拿不到不阻塞登录
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null, info = null) }
    }

    // ---------------- 登录 ----------------

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "请输入用户名和密码") }
            return
        }
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            when (val r = container.api.login(username, password)) {
                is ApiResult.Success -> {
                    val token = r.data.token
                    if (token.isNullOrBlank()) {
                        _state.update { it.copy(loading = false, error = "登录失败：服务端未返回 token") }
                    } else {
                        container.session.save(token)
                        _state.update { it.copy(loading = false, loggedIn = true) }
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    // ---------------- 注册 ----------------

    /** 发送注册验证码（§5.4 sendEmail，返回 emailCodeKey） */
    fun sendRegisterCode(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(error = "请先填写邮箱") }
            return
        }
        _state.update { it.copy(sendingCode = true, error = null, info = null) }
        viewModelScope.launch {
            when (val r = container.api.sendEmail(email)) {
                is ApiResult.Success -> {
                    emailCodeKey = r.data.emailCodeKey.orEmpty()
                    _state.update {
                        it.copy(sendingCode = false, info = "验证码已发送，有效期 5 分钟")
                    }
                    startCountdown(60)
                }
                is ApiResult.Error -> _state.update { it.copy(sendingCode = false, error = r.message) }
            }
        }
    }

    fun register(
        username: String,
        password: String,
        repeatPassword: String,
        email: String,
        emailCode: String,
        codeKey: String,
        inviteCode: String,
    ) {
        when {
            username.isBlank() || password.isBlank() -> {
                _state.update { it.copy(error = "请填写用户名和密码") }
                return
            }
            password != repeatPassword -> {
                _state.update { it.copy(error = "两次输入的密码不一致") }
                return
            }
            password.length < 6 -> {
                _state.update { it.copy(error = "密码至少 6 位") }
                return
            }
            email.isBlank() || emailCode.isBlank() -> {
                _state.update { it.copy(error = "请填写邮箱和验证码") }
                return
            }
        }
        val key = if (codeKey.isNotBlank()) codeKey else emailCodeKey
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            val r = container.api.register(
                username = username,
                password = password,
                repeatPassword = repeatPassword,
                email = email,
                emailCode = emailCode,
                emailCodeKey = key,
                inviteCode = inviteCode.takeIf { it.isNotBlank() },
            )
            when (r) {
                is ApiResult.Success -> {
                    // §5.4：注册不返回 token，注册成功后自动登录
                    _state.update { it.copy(loading = false, info = "注册成功，正在登录…") }
                    login(username, password)
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    // ---------------- 找回密码 ----------------

    fun sendForgotCode(identify: String, onKey: (String) -> Unit) {
        if (identify.isBlank()) {
            _state.update { it.copy(error = "请输入用户名或邮箱") }
            return
        }
        _state.update { it.copy(sendingCode = true, error = null, info = null) }
        viewModelScope.launch {
            when (val r = container.api.sendForgotPasswordEmail(identify)) {
                is ApiResult.Success -> {
                    val key = r.data.emailCodeKey.orEmpty()
                    emailCodeKey = key
                    onKey(key)
                    _state.update { it.copy(sendingCode = false, info = "验证码已发送，有效期 30 分钟") }
                    startCountdown(60)
                }
                is ApiResult.Error -> _state.update { it.copy(sendingCode = false, error = r.message) }
            }
        }
    }

    fun resetPassword(
        identify: String,
        emailCode: String,
        codeKey: String,
        password: String,
        repeatPassword: String,
        onSuccess: () -> Unit,
    ) {
        when {
            identify.isBlank() || emailCode.isBlank() -> {
                _state.update { it.copy(error = "请填写账号和验证码") }
                return
            }
            password.length < 6 -> {
                _state.update { it.copy(error = "密码至少 6 位") }
                return
            }
            password != repeatPassword -> {
                _state.update { it.copy(error = "两次输入的密码不一致") }
                return
            }
        }
        val key = if (codeKey.isNotBlank()) codeKey else emailCodeKey
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            val r = container.api.resetPassword(identify, emailCode, key, password, repeatPassword)
            when (r) {
                is ApiResult.Success -> {
                    _state.update { it.copy(loading = false, info = "重置成功，请用新密码登录") }
                    onSuccess()
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    private fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (i in seconds downTo 1) {
                _state.update { it.copy(codeCountdown = i) }
                delay(1000)
            }
            _state.update { it.copy(codeCountdown = 0) }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AuthViewModel(container) }
            }
    }
}
