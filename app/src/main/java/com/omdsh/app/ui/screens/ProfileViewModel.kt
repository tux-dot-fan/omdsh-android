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
import com.omdsh.app.data.local.LoadState
import com.omdsh.app.data.model.UserDetail
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.mapData
import com.omdsh.app.data.remote.UserCommentsResponse
import com.omdsh.app.data.remote.UserPostsResponse
import com.omdsh.app.data.remote.PointsResponse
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

    /**
     * 加载个人资料：缓存优先。
     *
     * 自己的资料和他人主页都先渲染缓存，避免网络慢时白屏。
     */
    fun load() {
        _state.update { it.copy(loading = it.profile == null, error = null) }
        viewModelScope.launch {
            val key = if (isSelf) "profile_self" else "profile_$username"
            container.cachedLoader.load(
                key = key,
                serializer = UserDetail.serializer(),
                fetch = {
                    val r = if (isSelf) container.api.profile() else container.api.userProfile(username)
                    r.mapData { it }
                },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> {
                        val p = st.value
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
                    is LoadState.Error -> _state.update { it.copy(loading = false, error = st.message) }
                    LoadState.Loading -> _state.update {
                        if (it.profile == null) it.copy(loading = true) else it
                    }
                }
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
                0 -> container.cachedLoader.load(
                    key = "user_posts_$name",
                    serializer = UserPostsResponse.serializer(),
                    fetch = {
                        container.api.userPosts(name).mapData {
                            UserPostsResponse(success = true, posts = it.posts, total = it.total)
                        }
                    },
                ).collect { st ->
                    when (st) {
                        is LoadState.Data -> _state.update {
                            it.copy(listLoading = false, posts = st.value.posts, listError = null)
                        }
                        is LoadState.Error -> _state.update { it.copy(listLoading = false, listError = st.message) }
                        LoadState.Loading -> Unit
                    }
                }
                1 -> container.cachedLoader.load(
                    key = "user_comments_$name",
                    serializer = UserCommentsResponse.serializer(),
                    fetch = {
                        container.api.userComments(name).mapData {
                            UserCommentsResponse(success = true, comments = it.comments, total = it.total)
                        }
                    },
                ).collect { st ->
                    when (st) {
                        is LoadState.Data -> _state.update {
                            it.copy(listLoading = false, comments = st.value.comments, listError = null)
                        }
                        is LoadState.Error -> _state.update { it.copy(listLoading = false, listError = st.message) }
                        LoadState.Loading -> Unit
                    }
                }
                2 -> container.cachedLoader.load(
                    key = "user_fav_$name",
                    serializer = UserPostsResponse.serializer(),
                    fetch = {
                        container.api.userFavorites(name).mapData {
                            UserPostsResponse(success = true, posts = it.posts, total = it.total)
                        }
                    },
                ).collect { st ->
                    when (st) {
                        is LoadState.Data -> _state.update {
                            it.copy(listLoading = false, favorites = st.value.posts, listError = null)
                        }
                        is LoadState.Error -> _state.update { it.copy(listLoading = false, listError = st.message) }
                        LoadState.Loading -> Unit
                    }
                }
                3 -> container.cachedLoader.load(
                    key = "user_points_$name",
                    serializer = PointsResponse.serializer(),
                    fetch = {
                        container.api.points(name).mapData {
                            PointsResponse(success = true, points = it.points, total = it.total)
                        }
                    },
                ).collect { st ->
                    when (st) {
                        is LoadState.Data -> _state.update {
                            it.copy(listLoading = false, points = st.value.points, listError = null)
                        }
                        is LoadState.Error -> _state.update { it.copy(listLoading = false, listError = st.message) }
                        LoadState.Loading -> Unit
                    }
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
