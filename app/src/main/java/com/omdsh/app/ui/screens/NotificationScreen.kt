package com.omdsh.app.ui.screens

import android.text.Html
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.ui.components.OmdshDivider
import com.omdsh.app.util.TimeFormat

/**
 * 通知页（规格 T8.1 / T8.2）。
 *
 * content 里带 HTML 锚点（<a href='/post/pXXX#cYYY'>），显示前用 Html.fromHtml 解析，
 * 并正则抽出 pid 做跳转。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    vm: NotificationViewModel,
    onBack: () -> Unit,
    onPostClick: (String) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        TopAppBar(
            title = { Text("通知", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                }
            },
            actions = {
                IconButton(onClick = { vm.markRead(null) }) {
                    Icon(Icons.Filled.DoneAll, contentDescription = "全部已读")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
        OmdshDivider(startOffset = 0.dp)

        // 不能用 return@Column 提前返回：Column 内容 lambda 里提前 return 会让
        // Compose group 栈失衡，触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。
        // 改成 if/else 分支，保证每一帧的 group 数量一致。
        val showList = state.messages.isNotEmpty()
        when {
            state.loading && state.messages.isEmpty() -> {
                com.omdsh.app.ui.components.LoadingState(Modifier.weight(1f))
            }
            state.error != null && state.messages.isEmpty() -> {
                com.omdsh.app.ui.components.ErrorState(
                    state.error!!,
                    modifier = Modifier.weight(1f),
                    onRetry = { vm.load() },
                )
            }
            !showList -> {
                com.omdsh.app.ui.components.EmptyState("暂无通知", Modifier.weight(1f))
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.messages, key = { it.id }) { msg ->
                        NotificationRow(msg, onPostClick) { vm.markRead(msg.id) }
                        OmdshDivider(startOffset = 62.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    msg: MessageDTO,
    onPostClick: (String) -> Unit,
    onClick: () -> Unit,
) {
    val pid = remember(msg.content) { extractPid(msg.content) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
                if (pid != null) onPostClick(pid)
            }
            // 未读行加浅底色，一眼能看出哪些还没读
            .background(if (msg.read) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // 未读左侧竖条
        if (!msg.read) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.width(9.dp))
        }
        com.omdsh.app.ui.components.Avatar(
            model = Config.avatarUrl(msg.from?.avatarUrl.orEmpty(), msg.from?.headImg),
            username = msg.from?.username.orEmpty(),
            size = 36.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = msg.from?.username.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = TimeFormat.short(msg.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(2.dp))
            // content 内嵌 HTML，必须解析后显示（规格 T8.2）
            Text(
                text = stripHtml(msg.content),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!msg.read) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "未读",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** 用 Html.fromHtml 剥掉锚点标签，只留可读文本。 */
private fun stripHtml(raw: String): String =
    runCatching { Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString() }
        .getOrDefault(raw)

/** 从 content 里抽出 /post/{pid} 形式的帖子 ID。 */
private fun extractPid(raw: String): String? {
    val marker = "/post/"
    val idx = raw.indexOf(marker)
    if (idx < 0) return null
    val rest = raw.substring(idx + marker.length)
    val end = rest.indexOfFirst { it == '\'' || it == '"' || it == '#' || it == ' ' }
    val pid = if (end < 0) rest else rest.substring(0, end)
    return pid.ifBlank { null }
}
