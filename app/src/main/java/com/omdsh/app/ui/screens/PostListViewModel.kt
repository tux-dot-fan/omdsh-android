package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.local.LoadState
import com.omdsh.app.data.model.Post
import com.omdsh.app.data.model.Tag
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.mapData
import com.omdsh.app.data.remote.PostsResponse
import com.omdsh.app.data.remote.TagsResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostListUiState(
    val loading: Boolean = false,
    /** 后台刷新中（已有内容在显示，不转圈）。 */
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val posts: List<Post> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val selectedTag: String? = null,
    val searchKey: String = "",
    val total: Int = 0,
    val hasMore: Boolean = true,
)

/**
 * 帖子列表（规格 T3）。
 *
 * ⚠️ 置顶帖怪癖（§5.2）：服务端把置顶帖固定塞在每一页开头，
 * 所以 page=1,size=2 实际返回 4 条（2 置顶 + 2 普通）。
 * 处理方式：
 *  1. 按 pid 去重，重复的置顶帖只在列表顶部保留一份
 *  2. 置顶帖固定排在最前
 *  3. 分页用 total 判断是否还有更多
 */
class PostListViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(PostListUiState())
    val state: StateFlow<PostListUiState> = _state.asStateFlow()

    private var page = 1

    init {
        loadTags()
        refresh(manual = false)
    }

    /**
     * 标签列表走缓存优先：先显示本地缓存，再后台刷新。
     * 标签变化极少，缓存命中率极高，切标签页秒开。
     */
    fun loadTags() {
        viewModelScope.launch {
            container.cachedLoader.load(
                key = "tags",
                serializer = TagsResponse.serializer(),
                fetch = { container.api.tags().mapData { TagsResponse(success = true, tags = it) } },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> _state.update { it.copy(tags = st.value.tags) }
                    is LoadState.Error -> Unit
                    LoadState.Loading -> Unit
                }
            }
        }
    }

    fun selectTag(tag: String?) {
        _state.value = _state.value.copy(selectedTag = tag)
        refresh(manual = false)
    }

    fun setSearchKey(key: String) {
        _state.value = _state.value.copy(searchKey = key)
    }

    fun search() = refresh(manual = false)

    /**
     * 刷新首页帖子：缓存优先。
     *
     * 关键点：有缓存时 loading 保持 false（列表直接显示旧数据，不转圈），
     * 网络回来后静默覆盖；只有「没缓存 + 网络中」才显示进度条。
     */
    /**
     * 刷新帖子列表。
     *
     * @param manual 用户手动点刷新。手动刷新会**跳过缓存直连网络**，
     *   并显示顶部进度条直到请求完成 —— 用户点了刷新就该看到"正在刷新"。
     *   自动刷新（首次进入 / 切标签）走缓存优先：先秒开旧内容，再静默更新。
     */
    fun refresh(manual: Boolean = false) {
        val tag = _state.value.selectedTag
        val key = _state.value.searchKey.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            page = 1
            if (manual) {
                // 手动刷新：有内容也转圈（进度条在列表顶部）
                _state.update { it.copy(refreshing = true, error = null) }
            }
            val flow = if (manual) {
                // 强制走网络，跳过缓存读取
                container.cachedLoader.loadFresh(
                    key = postCacheKey(tag, key),
                    serializer = PostsResponse.serializer(),
                    fetch = { fetchPosts(tag, key) },
                )
            } else {
                container.cachedLoader.load(
                    key = postCacheKey(tag, key),
                    serializer = PostsResponse.serializer(),
                    fetch = { fetchPosts(tag, key) },
                )
            }
            flow.collect { st ->
                when (st) {
                    is LoadState.Data -> {
                        val posts = dedupe(st.value.posts)
                        val total = st.value.total ?: posts.size
                        _state.update {
                            it.copy(
                                loading = false,
                                posts = posts,
                                total = total,
                                hasMore = posts.size < total,
                                error = null,
                                // fromCache=true 表示这份是旧缓存，网络还在后台跑
                                refreshing = st.fromCache,
                            )
                        }
                    }
                    is LoadState.Error -> {
                        // 有旧数据就保留，只提示错误；没有数据才清空
                        _state.update {
                            if (it.posts.isEmpty()) {
                                it.copy(loading = false, error = st.message, hasMore = false, refreshing = false)
                            } else {
                                it.copy(loading = false, error = st.message, refreshing = false)
                            }
                        }
                    }
                    LoadState.Loading -> {
                        // 只有在没有缓存内容时才整屏转圈；手动刷新用顶部进度条
                        _state.update { if (it.posts.isEmpty()) it.copy(loading = true) else it }
                    }
                }
            }
            _state.update { it.copy(loading = false, refreshing = false) }
        }
    }

    /** 统一的拉取逻辑（手动/自动共用）。 */
    private suspend fun fetchPosts(tag: String?, key: String?): ApiResult<PostsResponse> =
        container.api.postList(
            page = 1,
            size = PAGE_SIZE,
            tag = tag,
            key = key,
        ).mapData { PostsResponse(success = true, posts = it.posts, total = it.total) }

    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || !s.hasMore || s.loading) return

        viewModelScope.launch {
            _state.value = s.copy(loadingMore = true)
            page += 1
            when (val r = container.api.postList(
                page = page,
                size = PAGE_SIZE,
                tag = s.selectedTag,
                key = s.searchKey.takeIf { it.isNotBlank() },
            )) {
                is ApiResult.Success -> {
                    val combined = dedupe(s.posts + r.data.posts)
                    val total = r.data.total ?: combined.size
                    _state.value = _state.value.copy(
                        loadingMore = false,
                        posts = combined,
                        total = total,
                        hasMore = combined.size < total,
                    )
                }
                is ApiResult.Error -> {
                    // 失败时回退页码，避免死循环
                    page -= 1
                    _state.value = _state.value.copy(loadingMore = false, error = r.message)
                }
            }
        }
    }

    /**
     * 按 pid 去重，置顶帖排最前（§5.2 / T3.4）。
     */
    private fun dedupe(list: List<Post>): List<Post> {
        val seen = mutableSetOf<String>()
        val unique = list.filter { post ->
            val key = post.pid.ifBlank { post.title + post.createdAt }
            if (seen.contains(key)) false else { seen.add(key); true }
        }
        return unique.sortedByDescending { it.pinned }
    }

    companion object {
        const val PAGE_SIZE = 20

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PostListViewModel(container) }
            }

        /** 帖子列表缓存 key（按标签/搜索词区分）。 */
        fun postCacheKey(tag: String?, key: String?): String =
            "posts_" + (tag ?: "all") + "_" + (key ?: "")
    }
}
