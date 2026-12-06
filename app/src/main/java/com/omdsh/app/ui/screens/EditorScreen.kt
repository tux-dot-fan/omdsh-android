package com.omdsh.app.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omdsh.app.core.Config
import com.omdsh.app.ui.components.ErrorBox
import com.omdsh.app.ui.components.LoadingState
import com.omdsh.app.ui.components.MarkdownText

/**
 * 发帖 / 编辑帖子页（规格 T5.1 / T5.5 / T6）。
 *
 * - 标题 ≥ 4 字符、正文 ≥ 6 字符、标签必选（与服务端一致，T5.3）
 * - 工具栏：加粗 / 斜体 / 代码 / 链接 / 标题 / 插图
 * - 标签从 GET /api/go/list 拿，单选（服务端 post/new 用 tagId 单值）
 * - 阅读权限：0 公开 / 1..6 等级可见 / 999 私有
 * - 图片：从系统相册选，客户端预检 MIME 与 10 MB 上限（T6.2）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var readRole by remember { mutableStateOf(0) }
    var hideEnabled by remember { mutableStateOf(false) }
    var hideContent by remember { mutableStateOf("") }
    var payPoint by remember { mutableStateOf("") }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            snackbarHostState.showSnackbar("发布成功")
            onSaved(state.pid)
        }
    }
    LaunchedEffect(state.info) {
        state.info?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearError()
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val meta = readImageMeta(context, uri)
        if (meta == null) {
            vm.setError("无法读取所选文件")
            return@rememberLauncherForActivityResult
        }
        if (meta.mime.startsWith("image/") != true) {
            vm.setError("只支持上传图片文件")
            return@rememberLauncherForActivityResult
        }
        if (meta.size > Config.MAX_UPLOAD_BYTES) {
            vm.setError("图片不能超过 10 MB")
            return@rememberLauncherForActivityResult
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null) {
            vm.setError("读取图片失败")
            return@rememberLauncherForActivityResult
        }
        vm.uploadImage(bytes, meta.name, meta.mime)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isEdit) "编辑帖子" else "发布帖子") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.togglePreview() }) {
                        Icon(Icons.Filled.Preview, contentDescription = "预览")
                    }
                },
            )
        },
    ) { padding ->
        // 不能用 return@Scaffold 提前返回：Scaffold 内容 lambda 里提前 return 会让
        // Compose group 栈失衡，触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。
        if (state.loading) {
            LoadingState(Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                state.error?.let { ErrorBox(it) }

                if (state.preview) {
                    MarkdownText(
                        markdown = state.content,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                } else {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::setTitle,
                        label = { Text("标题（至少 4 个字符）") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )

                    // Markdown 工具栏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ToolButton("粗体", Icons.Filled.FormatBold) { vm.wrapSelection("**", "**") }
                        ToolButton("斜体", Icons.Filled.FormatItalic) { vm.wrapSelection("*", "*") }
                        ToolButton("标题", Icons.Filled.Title) { vm.wrapSelection("\n## ", "") }
                        ToolButton("代码", Icons.Filled.Code) { vm.wrapSelection("\n```\n", "\n```\n") }
                        ToolButton("链接", Icons.Filled.Link) { vm.wrapSelection("[", "](https://)") }
                        ToolButton("插图", Icons.Filled.Image) { picker.launch("image/*") }
                    }

                    OutlinedTextField(
                        value = state.content,
                        onValueChange = vm::setContent,
                        label = { Text("正文（支持 Markdown，至少 6 个字符）") },
                        minLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                // 标签（必选，单选）
                Text(
                    "标签（必选）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.tags.forEach { tag ->
                        FilterChip(
                            selected = state.tagId == tag.id,
                            onClick = { vm.setTagId(tag.id) },
                            label = { Text(tag.name) },
                        )
                    }
                }

                // 阅读权限
                Text(
                    "阅读权限",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    readRoles.forEach { (value, label) ->
                        FilterChip(
                            selected = readRole == value,
                            onClick = { readRole = value },
                            label = { Text(label) },
                        )
                    }
                }

                // 高级项：付费隐藏段落（T5.5）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = hideEnabled,
                        onClick = { hideEnabled = !hideEnabled },
                        label = { Text("付费隐藏段落") },
                    )
                    if (hideEnabled) {
                        OutlinedTextField(
                            value = hideContent,
                            onValueChange = { hideContent = it },
                            label = { Text("隐藏内容") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = payPoint,
                            onValueChange = { payPoint = it.filter(Char::isDigit) },
                            label = { Text("积分") },
                            singleLine = true,
                            modifier = Modifier.size(width = 92.dp, height = 64.dp),
                        )
                    }
                }

                if (state.uploading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Text("图片上传中…")
                    }
                }

                Button(
                    onClick = {
                        vm.save(
                            readRole = readRole,
                            hide = hideEnabled,
                            hideContent = hideContent.takeIf { hideEnabled && it.isNotBlank() },
                            payPoint = payPoint.toIntOrNull() ?: 0,
                        )
                    },
                    enabled = !state.saving && !state.uploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text(if (state.saving) "发布中…" else "发布")
                }
            }
        }
    }
}

/** 阅读权限选项：0 公开 / 1..6 等级可见 / 999 私有（规格 §5.2）。 */
private val readRoles = listOf(
    0 to "公开",
    1 to "Lv1",
    2 to "Lv2",
    3 to "Lv3",
    4 to "Lv4",
    5 to "Lv5",
    6 to "Lv6",
    999 to "私有",
)

@Composable
private fun ToolButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = text)
    }
}

private data class ImageMeta(val name: String, val mime: String, val size: Long)

/** 读取所选图片的展示名、MIME 与大小。 */
private fun readImageMeta(context: Context, uri: Uri): ImageMeta? {
    var name = "image.jpg"
    var size = 0L
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idxName = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val idxSize = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (idxName >= 0 && !cursor.isNull(idxName)) name = cursor.getString(idxName)
            if (idxSize >= 0 && !cursor.isNull(idxSize)) size = cursor.getLong(idxSize)
        }
    }
    val mime = context.contentResolver.getType(uri) ?: guessMime(name)
    if (size == 0L) {
        // 有些 provider 不返回 SIZE，退回实际读取长度
        size = context.contentResolver.openInputStream(uri)?.use { it.readBytes().size.toLong() } ?: 0L
    }
    return ImageMeta(name, mime, size)
}

private fun guessMime(name: String): String = when {
    name.endsWith(".png", true) -> "image/png"
    name.endsWith(".gif", true) -> "image/gif"
    name.endsWith(".webp", true) -> "image/webp"
    name.endsWith(".bmp", true) -> "image/bmp"
    else -> "image/jpeg"
}
