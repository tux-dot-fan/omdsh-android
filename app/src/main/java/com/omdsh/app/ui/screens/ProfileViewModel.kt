package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.model.CommentWithPost
import com.omdsh.app.data.model.PointHistory
import com.omdsh.app.data.model.Post
import com.omdsh.app.data.model.UserDetail
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 「我的」页 + 用户主页（规格 T7.1 / T7.3 / T7.4）。
 *
 * 两个页面共用同一套状态结构：
 *  - profile：POST /api/member/profile（自己的）或 POST /api/member/{username}（他人）
 *  - 四个 Tab：发帖 / 评论 / 收藏 / 积分
 */
data class ProfileUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val profile: UserDetail? = null,
    val tab: Int = 0,
    val posts: List<Post> = emptyList(),
    val comments: List<CommentWithPost> = emptyList(),
    val favorites: List<Post> = emptyList(),
    val points: List<PointHistory> = emptyList(),
    val listLoading: Boolean = false,
    val listError: String? = null,
    val toast: String? = null,
    val signing: Boolean = false,
)

class ProfileViewModel(
    private val container: AppContainer,
    private val username: String = "",
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    /** 自己看自己时为 true，签到等操作只对自己的账号可用。 */
    val isSelf: Boolean get() = username.isBlank()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val r = if (isSelf) container.api.profile() else container.api.userProfile(username)
            when (r) {
                is ApiResult.Success -> {
                    val p = r.data
                    // 用户不存在时服务端返回 {} —— 全空字段视为不存在（§7 事实）
                    val empty = p.username.isBlank() && p.id == 0 && p.uid.isBlank()
                    _state.update {
                        it.copy(
                            loading = false,
                            profile = if (empty) null else p,
                            error = if (empty) "用户不存在" else null,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
            if (!isSelf) loadTab(_state.value.tab)
        }
    }

    fun selectTab(index: Int) {
        _state.update { it.copy(tab = index) }
        loadTab(index)
    }

    private fun loadTab(index: Int) {
        val name = username.ifBlank { _state.value.profile?.username.orEmpty() }
        if (name.isBlank()) return
        _state.update { it.copy(listLoading = true, listError = null) }
        viewModelScope.launch {
            when (index) {
                0 -> when (val r = container.api.userPosts(name)) {
                    is ApiResult.Success -> _state.update {
                        it.copy(listLoading = false, posts = r.data.posts, listError = null)
                    }
                    is ApiResult.Error -> _state.update { it.copy(listLoading = false, listError = r.message) }
                }
                1 -> when (val r = container.api.userComments(name)) {
                    is ApiResult.Success -> _state.update {
                        it.copy(listLoading = false, comments = r.data.comments, listError = null)
                    }
                    is ApiResult.Error -> _state.update { it.copy(listLoading = false, listError = r.message) }
                }
                2 -> when (val r = container.api.userFavorites(name)) {
                    is ApiResult.Success -> _state.update {
                        it.copy(listLoading = false, favorites = r.data.posts, listError = null)
                    }
                    is ApiResult.Error -> _state.update { it.copy(listLoading = false, listError = r.message) }
                }
                3 -> when (val r = container.api.points(name)) {
                    is ApiResult.Success -> _state.update {
                        it.copy(listLoading = false, points = r.data.points, listError = null)
                    }
                    is ApiResult.Error -> _state.update { it.copy(listLoading = false, listError = r.message) }
                }
            }
        }
    }

    /** T7.2 每日签到，成功后刷新积分。 */
    fun signIn() {
        if (_state.value.signing) return
        _state.update { it.copy(signing = true) }
        viewModelScope.launch {
            when (val r = container.api.signIn()) {
                is ApiResult.Success -> {
                    // 服务端会返回具体文案（如"签到成功,获得5积分"），优先用它
                    _state.update {
                        it.copy(
                            signing = false,
                            toast = r.data.message?.takeIf { m -> m.isNotBlank() } ?: "签到成功",
                        )
                    }
                    load()
                    loadTab(3)
                }
                is ApiResult.Error -> _state.update { it.copy(signing = false, toast = r.message) }
            }
        }
    }

    fun clearToast() = _state.update { it.copy(toast = null) }

    companion object {
        fun factory(container: AppContainer, username: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ProfileViewModel(container, username) }
            }
    }
}
