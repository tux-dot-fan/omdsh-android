package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.data.remote.ApiResult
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

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = container.api.messages()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        messages = r.data.messages,
                        unread = r.data.messages.count { m -> !m.read },
                    )
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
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
