package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.model.Comment
import com.omdsh.app.data.model.Post
import com.omdsh.app.data.model.UserCandidate
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.OmdshApi
import com.omdsh.app.data.remote.UserSearchService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PostDetailUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val post: Post? = null,
    val comments: List<Comment> = emptyList(),
    val commentTotal: Int = 0,
    val commentPage: Int = 1,
    val hasMoreComments: Boolean = false,
    val postingComment: Boolean = false,
    val toast: String? = null,
    /** @提及的候选用户 */
    val candidates: List<UserCandidate> = emptyList(),
    val candidatesLoading: Boolean = false,
)

/**
 * 帖子详情 + 评论（规格 T4）。
 *
 * 注意：详情接口是 POST /api/post/{pid}（GET 会 404）。
 * body 里的 count:true 才会计浏览量（T4.1）。
 */
class PostDetailViewModel(
    private val api: OmdshApi,
    private val userSearch: UserSearchService,
) : ViewModel() {

    private val _state = MutableStateFlow(PostDetailUiState())
    val state: StateFlow<PostDetailUiState> = _state.asStateFlow()

    private var pid: String = ""

    /**
     * 搜索 @提及 的候选用户。
     *
     * 服务端没有用户搜索接口，由 UserSearchService 聚合热门用户、
     * 帖子作者和精确匹配得到。
     */
    fun searchCandidates(keyword: String) {
        _state.value = _state.value.copy(candidatesLoading = true)
        viewModelScope.launch {
            val list = userSearch.search(keyword)
            _state.value = _state.value.copy(candidatesLoading = false, candidates = list)
        }
    }

    fun load(postId: String) {
        pid = postId
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            when (val r = api.postDetail(pid, page = 1, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    val post = r.data.post
                    val comments = post?.comments ?: emptyList()
                    _state.value = _state.value.copy(
                        loading = false,
                        post = post,
                        comments = comments,
                        commentTotal = post?.count?.comments ?: comments.size,
                        commentPage = 1,
                        hasMoreComments = comments.size < (post?.count?.comments ?: comments.size),
                        error = null,
                    )
                }
                is ApiResult.Error -> {
                    _state.value = _state.value.copy(loading = false, error = r.message)
                }
            }
        }
    }

    /** 加载更多评论（T4.4） */
    fun loadMoreComments() {
        val s = _state.value
        if (!s.hasMoreComments) return
        viewModelScope.launch {
            val next = s.commentPage + 1
            when (val r = api.postDetail(pid, page = next, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    val more = r.data.post?.comments ?: emptyList()
                    val merged = (s.comments + more).distinctBy { it.cid }
                    val total = r.data.post?.count?.comments ?: merged.size
                    _state.value = _state.value.copy(
                        comments = merged,
                        commentPage = next,
                        hasMoreComments = merged.size < total,
                    )
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    /** 发评论（T4.5） */
    fun postComment(content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(postingComment = true)
            when (val r = api.newComment(pid, content)) {
                is ApiResult.Success -> {
                    val newComment = r.data.comment
                    _state.value = _state.value.copy(
                        postingComment = false,
                        comments = if (newComment != null) {
                            listOf(newComment) + _state.value.comments
                        } else {
                            _state.value.comments
                        },
                        toast = "评论成功",
                    )
                    load(pid) // 重新拉取以同步楼层号与计数
                }
                is ApiResult.Error -> {
                    _state.value = _state.value.copy(postingComment = false, toast = r.message)
                }
            }
        }
    }

    /** 顶帖 toggle（T4.6）：UI 先切换，失败回滚 */
    fun toggleSupport() {
        val post = _state.value.post ?: return
        val before = post.support
        _state.value = _state.value.copy(post = post.copy(support = !before))
        viewModelScope.launch {
            when (val r = api.support(post.pid)) {
                is ApiResult.Success -> Unit
                is ApiResult.Error -> {
                    _state.value = _state.value.copy(
                        post = _state.value.post?.copy(support = before),
                        toast = r.message,
                    )
                }
            }
        }
    }

    /** 收藏 toggle（T4.6） */
    fun toggleFavorite() {
        val post = _state.value.post ?: return
        val before = post.fav
        _state.value = _state.value.copy(post = post.copy(fav = !before))
        viewModelScope.launch {
            when (val r = api.favorite(post.pid)) {
                is ApiResult.Success -> Unit
                is ApiResult.Error -> {
                    _state.value = _state.value.copy(
                        post = _state.value.post?.copy(fav = before),
                        toast = r.message,
                    )
                }
            }
        }
    }

    /** 评论点赞 / 点踩 toggle（T4.3）：消耗 1 积分 */
    fun toggleCommentLike(cid: String, like: Boolean) {
        val comments = _state.value.comments.map { c ->
            if (c.cid != cid) return@map c
            if (like) {
                c.copy(
                    like = !c.like,
                    dislike = if (!c.like) false else c.dislike,
                    likeCount = if (c.like) c.likeCount - 1 else c.likeCount + 1,
                )
            } else {
                c.copy(
                    dislike = !c.dislike,
                    like = if (!c.dislike) false else c.like,
                    dislikeCount = if (c.dislike) c.dislikeCount - 1 else c.dislikeCount + 1,
                )
            }
        }
        _state.value = _state.value.copy(comments = comments)
        viewModelScope.launch {
            val r = if (like) api.likeComment(cid) else api.dislikeComment(cid)
            if (r is ApiResult.Error) {
                load(pid)
                _state.value = _state.value.copy(toast = r.message)
            }
        }
    }

    /** 解锁付费隐藏段落（T4.8）：真实扣积分 */
    fun payToUnlock() {
        val post = _state.value.post ?: return
        viewModelScope.launch {
            when (val r = api.payPost(post.pid)) {
                is ApiResult.Success -> {
                    val extra = r.data.content
                    _state.value = _state.value.copy(
                        post = _state.value.post?.let {
                            it.copy(
                                hide = false,
                                content = if (extra.isNullOrBlank()) it.content else it.content + "\n\n" + extra,
                            )
                        },
                        toast = "解锁成功",
                    )
                }
                is ApiResult.Error -> _state.value = _state.value.copy(toast = r.message)
            }
        }
    }

    fun clearToast() {
        _state.value = _state.value.copy(toast = null)
    }

    companion object {
        const val COMMENT_PAGE_SIZE = 20

        fun factory(
            api: OmdshApi,
            userSearch: UserSearchService,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PostDetailViewModel(api, userSearch) }
            }
    }
}
