package com.omdsh.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.model.Tag
import com.omdsh.app.data.remote.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 发帖 / 编辑帖子（规格 T5）。
 *
 * §5.2：post/new 使用 tagId: Int（单个标签）；编辑同样走 post/new 带 pid。
 */
data class EditorUiState(
    val pid: String = "",
    val title: String = "",
    val content: String = "",
    val tagId: Int = 0,
    val tags: List<Tag> = emptyList(),
    val preview: Boolean = false,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val uploading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val saved: Boolean = false,
)

class EditorViewModel(
    private val container: AppContainer,
    private val pid: String = "",
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState(pid = pid))
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    val isEdit: Boolean get() = pid.isNotBlank()

    init {
        viewModelScope.launch {
            when (val r = container.api.tags()) {
                is ApiResult.Success -> _state.update { it.copy(tags = r.data) }
                is ApiResult.Error -> Unit
            }
        }
        if (isEdit) loadForEdit()
    }

    private fun loadForEdit() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            when (val r = container.api.postDetail(pid)) {
                is ApiResult.Success -> {
                    val p = r.data.post
                    _state.update {
                        it.copy(
                            loading = false,
                            title = p?.title.orEmpty(),
                            content = p?.content.orEmpty(),
                            tagId = p?.tagId ?: 0,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v) }
    fun setContent(v: String) = _state.update { it.copy(content = v) }
    fun setTagId(v: Int) = _state.update { it.copy(tagId = v) }
    fun setError(message: String) = _state.update { it.copy(error = message) }

    /**
     * 在正文里插入 Markdown 片段（T5.1 工具栏）。
     * 用前后包裹符实现「选中文字加粗 / 插入链接」这类语义。
     */
    fun wrapSelection(prefix: String, suffix: String) {
        _state.update { it.copy(content = prefix + it.content + suffix) }
    }

    fun togglePreview() = _state.update { it.copy(preview = !it.preview) }
    fun clearError() = _state.update { it.copy(error = null, info = null) }

    /**
     * 上传图片，成功后把 `![](url)` 插入正文（§5.3 / T6.3）。
     */
    fun uploadImage(bytes: ByteArray, fileName: String, mime: String) {
        _state.update { it.copy(uploading = true, error = null) }
        viewModelScope.launch {
            when (val r = container.api.uploadImage(bytes, fileName, mime)) {
                is ApiResult.Success -> {
                    val url = r.data
                    _state.update {
                        it.copy(
                            uploading = false,
                            content = it.content + "\n\n![](" + url + ")\n",
                            info = "图片已插入正文",
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(uploading = false, error = r.message) }
            }
        }
    }

    /**
     * 发布 / 保存。
     *
     * 校验与服务端保持一致（T5.3）：标题 ≥ 4、正文 ≥ 6、标签必选。
     */
    fun save(
        readRole: Int = 0,
        hide: Boolean = false,
        hideContent: String? = null,
        payPoint: Int = 0,
    ) {
        val s = _state.value
        if (s.title.trim().length < 4) {
            _state.update { it.copy(error = "标题至少 4 个字符") }
            return
        }
        if (s.content.trim().length < 6) {
            _state.update { it.copy(error = "正文至少 6 个字符") }
            return
        }
        if (s.tagId <= 0) {
            _state.update { it.copy(error = "请选择标签") }
            return
        }
        _state.update { it.copy(saving = true, error = null, info = null) }
        viewModelScope.launch {
            val r = container.api.newPost(
                title = s.title.trim(),
                content = s.content,
                tagId = s.tagId,
                pid = s.pid.ifBlank { null },
                readRole = readRole,
                hide = hide,
                hideContent = hideContent,
                payPoint = payPoint,
            )
            when (r) {
                is ApiResult.Success -> {
                    val newPid = r.data.pid ?: s.pid
                    _state.update { it.copy(saving = false, saved = true, pid = newPid) }
                }
                is ApiResult.Error -> _state.update { it.copy(saving = false, error = r.message) }
            }
        }
    }

    companion object {
        /** Compose viewModel() 工厂（需要 container + pid）。 */
        fun factory(container: AppContainer, pid: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { EditorViewModel(container, pid) }
            }
    }
}
