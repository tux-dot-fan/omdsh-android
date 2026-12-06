package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.model.Post
import com.omdsh.app.data.model.Tag
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.OmdshApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PostListUiState(
    val loading: Boolean = false,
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
class PostListViewModel(private val api: OmdshApi) : ViewModel() {

    private val _state = MutableStateFlow(PostListUiState())
    val state: StateFlow<PostListUiState> = _state.asStateFlow()

    private var page = 1

    init {
        loadTags()
        refresh()
    }

    fun loadTags() {
        viewModelScope.launch {
            when (val r = api.tags()) {
                is ApiResult.Success -> _state.value = _state.value.copy(tags = r.data)
                is ApiResult.Error -> Unit
            }
        }
    }

    fun selectTag(tag: String?) {
        _state.value = _state.value.copy(selectedTag = tag)
        refresh()
    }

    fun setSearchKey(key: String) {
        _state.value = _state.value.copy(searchKey = key)
    }

    fun search() = refresh()

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            page = 1
            when (val r = api.postList(
                page = 1,
                size = PAGE_SIZE,
                tag = _state.value.selectedTag,
                key = _state.value.searchKey.takeIf { it.isNotBlank() },
            )) {
                is ApiResult.Success -> {
                    val posts = dedupe(r.data.posts)
                    _state.value = _state.value.copy(
                        loading = false,
                        posts = posts,
                        total = r.data.total ?: posts.size,
                        hasMore = posts.size < (r.data.total ?: posts.size),
                        error = null,
                    )
                }
                is ApiResult.Error -> {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = r.message,
                        posts = emptyList(),
                        hasMore = false,
                    )
                }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || !s.hasMore || s.loading) return

        viewModelScope.launch {
            _state.value = s.copy(loadingMore = true)
            page += 1
            when (val r = api.postList(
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

        fun factory(api: OmdshApi): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PostListViewModel(api) }
            }
    }
}
