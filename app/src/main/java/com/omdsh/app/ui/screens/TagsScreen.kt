package com.omdsh.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.HotUser
import com.omdsh.app.data.model.Tag
import com.omdsh.app.ui.components.ErrorBox

/**
 * 标签页（规格 T10.2 底部导航第 2 项）。
 *
 * 展示全部标签 + 热门用户；点标签跳回首页并按标签过滤。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
    api: com.omdsh.app.data.remote.OmdshApi,
    onTagClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    var tags by remember { mutableStateOf<List<Tag>>(emptyList()) }
    var hotUsers by remember { mutableStateOf<List<HotUser>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        when (val r = api.tags()) {
            is com.omdsh.app.data.remote.ApiResult.Success -> tags = r.data
            is com.omdsh.app.data.remote.ApiResult.Error -> error = r.message
        }
        when (val r = api.hotUsers()) {
            is com.omdsh.app.data.remote.ApiResult.Success -> hotUsers = r.data
            is com.omdsh.app.data.remote.ApiResult.Error -> if (error == null) error = r.message
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("标签") })
        // 注意：这里不能用 return@Column 提前返回。Column 的内容 lambda 会被编译成
        // 带 group 标记的 Compose 组，提前 return 会让 group 栈失衡，
        // 触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。改用 if/else 分支。
        if (loading) {
            com.omdsh.app.ui.components.LoadingState(Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                error?.let { item { ErrorBox(it) } }

                item {
                    Text(
                        "标签",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(4.dp),
                    )
                }
                items(tags, key = { it.id }) { tag ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTagClick(tag.enName.ifBlank { tag.name }) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tag.name.ifBlank { tag.enName },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                if (tag.desc.isNotBlank()) {
                                    Text(
                                        text = tag.desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = "${tag.count}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "热门用户",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(4.dp),
                    )
                }
                items(hotUsers, key = { it.uid }) { u ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUserClick(u.username) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = Config.avatarUrl(u.avatarUrl, u.headImg),
                            contentDescription = u.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(u.username, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${u.points} 积分",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
        }
        }
    }
}
