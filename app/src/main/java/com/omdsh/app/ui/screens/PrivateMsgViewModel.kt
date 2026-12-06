package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.data.model.UserCandidate
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 私信页（规格 T8.4 / T8.5）。
 *
 * ⚠️ 线上实测 /api/member/privateMsgList 恒返回 success=false「用户不存在」，
 * 但 /api/member/privateMsg（单会话）可用。所以这里：
 *  1. 先试会话列表，失败不阻断
 *  2. 允许直接输入对方用户名开聊
 */
data class PrivateMsgUiState(
    val loading: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val conversations: List<MessageDTO> = emptyList(),
    /** 当前会话对方用户名 */
    val peer: String = "",
    val messages: List<MessageDTO> = emptyList(),
    val draft: String = "",
    /** 用户候选搜索结果（@提及 / 选人聊天） */
    val candidates: List<UserCandidate> = emptyList(),
    val candidatesLoading: Boolean = false,
)

class PrivateMsgViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _state = MutableStateFlow(PrivateMsgUiState())
    val state: StateFlow<PrivateMsgUiState> = _state.asStateFlow()

    init {
        loadConversations()
    }

    fun loadConversations() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = container.api.privateMsgList()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, conversations = r.data.list)
                }
                is ApiResult.Error -> {
                    // 会话列表不可用时不清空已有数据，只提示
                    _state.update { it.copy(loading = false, error = r.message) }
                }
            }
        }
    }

    fun setDraft(v: String) = _state.update { it.copy(draft = v) }

    /**
     * 搜索候选用户。
     *
     * 服务端无用户搜索接口，这里由 UserSearchService 聚合热门用户、
     * 帖子作者和精确匹配得到。
     */
    fun searchCandidates(keyword: String) {
        _state.update { it.copy(candidatesLoading = true) }
        viewModelScope.launch {
            val list = container.userSearch.search(keyword)
            _state.update { it.copy(candidatesLoading = false, candidates = list) }
        }
    }

    /** 打开某个会话（调用即标记已读）。 */
    fun openConversation(username: String) {
        if (username.isBlank()) return
        _state.update { it.copy(peer = username, loading = true, error = null) }
        viewModelScope.launch {
            when (val r = container.api.privateMessages(username)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, messages = r.data.list)
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun send() {
        val s = _state.value
        val text = s.draft.trim()
        if (text.isBlank() || s.peer.isBlank()) return
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            when (val r = container.api.sendMessage(s.peer, text)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(sending = false, draft = "") }
                    openConversation(s.peer)
                }
                is ApiResult.Error -> _state.update { it.copy(sending = false, error = r.message) }
            }
        }
    }

    fun clearError() = _state.update { it.copy(error = null, info = null) }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PrivateMsgViewModel(container) }
            }
    }
}
