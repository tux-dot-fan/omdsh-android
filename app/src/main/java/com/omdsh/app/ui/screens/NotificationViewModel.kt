package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.local.LoadState
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.mapData
import com.omdsh.app.data.remote.MessagesResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 通知页（规格 T8.1）。
 *
 * 注意 content 里嵌了 HTML 锚点，UI 侧用正则抽出 pid/cid 做跳转（T8.2）。
 */
data class NotificationUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val messages: List<MessageDTO> = emptyList(),
    val unread: Int = 0,
)

class NotificationViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationUiState())
    val state: StateFlow<NotificationUiState> = _state.asStateFlow()

    init {
        load()
    }

    /**
     * 加载通知：缓存优先。
     *
     * 有缓存时 loading 保持 false（直接显示旧通知，不转圈），
     * 网络回来后静默覆盖；网络失败且没有缓存才显示错误页。
     */
    fun load() {
        _state.update { it.copy(loading = it.messages.isEmpty(), error = null) }
        viewModelScope.launch {
            container.cachedLoader.load(
                key = "notifications",
                serializer = MessagesResponse.serializer(),
                fetch = {
                    container.api.messages().mapData {
                        MessagesResponse(success = true, messages = it.messages, total = it.total)
                    }
                },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> _state.update {
                        it.copy(
                            loading = false,
                            messages = st.value.messages,
                            unread = st.value.messages.count { m -> !m.read },
                            error = null,
                        )
                    }
                    is LoadState.Error -> _state.update {
                        // 有旧数据就保留，只在顶部提示；没有数据才显示错误页
                        if (it.messages.isEmpty()) {
                            it.copy(loading = false, error = st.message)
                        } else {
                            it.copy(loading = false, error = st.message)
                        }
                    }
                    LoadState.Loading -> _state.update {
                        if (it.messages.isEmpty()) it.copy(loading = true) else it
                    }
                }
            }
        }
    }

    /** 标记单条已读；messageId 为 null 表示全部已读（T8.3）。 */
    fun markRead(messageId: Int?) {
        viewModelScope.launch {
            container.api.readMessages(messageId)
            load()
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { NotificationViewModel(container) }
            }
    }
}
