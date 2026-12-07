package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.local.LoadState
import com.omdsh.app.data.model.Conversation
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.data.model.UserBrief
import com.omdsh.app.data.model.UserCandidate
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.mapData
import com.omdsh.app.data.remote.PrivateMsgResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 私信 ViewModel。
 *
 * 接口事实（线上实测 2026-12-06）：
 *  - POST /api/member/privateMsg      → 我的全部私信（分页参数 page/size）
 *  - POST /api/member/privateMsgList  → 与某个用户的会话记录（fromUsername，最多 50 条）
 *  - POST /api/member/sendMsg         → 发私信（toUser / content）
 *
 * 会话列表是客户端按对方用户名聚合出来的，服务端没有会话概念。
 */
data class PrivateMsgUiState(
    /** 会话列表加载中 */
    val loading: Boolean = false,
    /** 当前会话消息加载中 */
    val loadingMessages: Boolean = false,
    val sending: Boolean = false,
    /** 会话列表错误 */
    val error: String? = null,
    /** 会话内错误（发送失败等） */
    val chatError: String? = null,
    val conversations: List<Conversation> = emptyList(),
    /** 当前会话对方用户名 */
    val peer: String = "",
    /** 当前会话对方资料（用于顶栏头像） */
    val peerUser: UserBrief? = null,
    val messages: List<MessageDTO> = emptyList(),
    val draft: String = "",
    /** 用户候选搜索结果（@提及 / 选人聊天） */
    val candidates: List<UserCandidate> = emptyList(),
    val candidatesLoading: Boolean = false,
)

class PrivateMsgViewModel(
    private val container: AppContainer,
    private val myUsername: String,
) : ViewModel() {

    private val _state = MutableStateFlow(PrivateMsgUiState())
    val state: StateFlow<PrivateMsgUiState> = _state.asStateFlow()

    init {
        loadConversations()
    }

    /**
     * 拉取我的私信并聚合成会话列表：缓存优先。
     *
     * 私信是用户最常看也最怕等待的页面 —— 有缓存就直接渲染会话列表，
     * 网络结果回来后静默刷新（新建的消息会自动出现）。
     */
    fun loadConversations() {
        _state.update { it.copy(loading = it.conversations.isEmpty(), error = null) }
        viewModelScope.launch {
            container.cachedLoader.load(
                key = "private_msgs_$myUsername",
                serializer = PrivateMsgResponse.serializer(),
                fetch = {
                    container.api.privateMsgList().mapData {
                        PrivateMsgResponse(success = true, list = it.list, total = it.total)
                    }
                },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> _state.update {
                        it.copy(
                            loading = false,
                            conversations = buildConversations(st.value.list, myUsername),
                            error = null,
                        )
                    }
                    is LoadState.Error -> _state.update {
                        it.copy(loading = false, error = st.message)
                    }
                    LoadState.Loading -> _state.update {
                        if (it.conversations.isEmpty()) it.copy(loading = true) else it
                    }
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
        _state.update {
            it.copy(peer = username, loadingMessages = true, chatError = null, messages = emptyList())
        }
        viewModelScope.launch {
            when (val r = container.api.privateMessages(username)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loadingMessages = false,
                        messages = r.data.list,
                        peerUser = r.data.list.firstNotNullOfOrNull { m -> otherBrief(m, myUsername) },
                        // 打开会话即视为已读，清掉列表里的未读点
                        conversations = it.conversations.map { c ->
                            if (c.peer == username) c.copy(unread = 0) else c
                        },
                    )
                }
                is ApiResult.Error -> _state.update {
                    it.copy(loadingMessages = false, chatError = r.message)
                }
            }
        }
    }

    /** 发送消息。成功后重新拉取当前会话，保证顺序和服务端一致。 */
    fun send() {
        val s = _state.value
        val text = s.draft.trim()
        if (text.isBlank() || s.peer.isBlank()) return
        _state.update { it.copy(sending = true, chatError = null) }
        viewModelScope.launch {
            when (val r = container.api.sendMessage(s.peer, text)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(sending = false, draft = "") }
                    openConversation(s.peer)
                }
                is ApiResult.Error -> _state.update {
                    it.copy(sending = false, chatError = r.message)
                }
            }
        }
    }

    fun clearChatError() = _state.update { it.copy(chatError = null) }

    /** 关闭当前会话，回到会话列表。 */
    fun closeConversation() = _state.update {
        it.copy(peer = "", messages = emptyList(), peerUser = null, chatError = null)
    }

    fun clearError() = _state.update { it.copy(error = null) }

    companion object {

        /**
         * 把扁平私信列表聚合成会话列表。
         *
         * 对方 = 不是我的那一端（from / to）；如果 to 缺失，就用 from。
         */
        fun buildConversations(list: List<MessageDTO>, my: String): List<Conversation> {
            val map = LinkedHashMap<String, Conversation>()
            for (m in list) {
                val fromName = m.from?.username.orEmpty()
                val toName = m.to?.username.orEmpty()
                val other = when {
                    toName.isNotBlank() && toName != my -> m.to
                    fromName.isNotBlank() && fromName != my -> m.from
                    else -> null
                } ?: continue
                val peerName = other?.username.orEmpty()
                if (peerName.isBlank()) continue
                val old = map[peerName]
                val newer = old == null || m.createdAt > old.lastAt
                val unread = (old?.unread ?: 0) +
                    (if (!m.read && fromName != my) 1 else 0)
                map[peerName] = Conversation(
                    peer = peerName,
                    avatarUrl = other?.avatarUrl.orEmpty(),
                    headImg = other?.headImg,
                    lastContent = if (newer) m.content else old!!.lastContent,
                    lastAt = if (newer) m.createdAt else old!!.lastAt,
                    unread = unread,
                )
            }
            return map.values.sortedByDescending { it.lastAt }
        }

        /** 取消息里"对方"的资料。 */
        fun otherBrief(m: MessageDTO, my: String): UserBrief? {
            val fromName = m.from?.username.orEmpty()
            val toName = m.to?.username.orEmpty()
            return when {
                toName.isNotBlank() && toName != my -> m.to
                fromName.isNotBlank() && fromName != my -> m.from
                else -> null
            }
        }

        fun factory(container: AppContainer, myUsername: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PrivateMsgViewModel(container, myUsername) }
            }
    }
}
