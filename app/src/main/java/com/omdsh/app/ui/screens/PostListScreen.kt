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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.Post
import com.omdsh.app.ui.components.EmptyState
import com.omdsh.app.ui.components.ErrorState
import com.omdsh.app.ui.components.LoadMoreFooter
import com.omdsh.app.ui.components.LoadingState
import com.omdsh.app.util.TimeFormat

/**
 * 帖子列表页（规格 T3.1 / T3.3）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostListScreen(
    viewModel: PostListViewModel,
    onPostClick: (String) -> Unit,
    onCreatePost: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // 上拉加载更多（滚到底部触发）
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { last ->
                if (last != null && last >= state.posts.size - 3 && state.posts.isNotEmpty()) {
                    viewModel.loadMore()
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Oh My DSH") },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                    }
                },
            )
        },
        floatingActionButton = {
            if (onCreatePost != null) {
                FloatingActionButton(onClick = onCreatePost) {
                    Icon(Icons.Filled.Add, contentDescription = "发帖")
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // 搜索框（T3.3）
            OutlinedTextField(
                value = state.searchKey,
                onValueChange = viewModel::setSearchKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜索标题关键词") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "搜索") },
                singleLine = true,
                trailingIcon = {
                    Text(
                        "搜索",
                        modifier = Modifier
                            .clickable { viewModel.search() }
                            .padding(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )

            // 标签横向 Tab（T3.1）
            if (state.tags.isNotEmpty()) {
                ScrollableTabRow(
                    selectedTabIndex = state.tags.indexOfFirst { it.enName == state.selectedTag }
                        .let { if (it < 0) 0 else it },
                    edgePadding = 8.dp,
                ) {
                    state.tags.forEach { tag ->
                        val idx = state.tags.indexOf(tag)
                        Tab(
                            selected = tag.enName == state.selectedTag,
                            onClick = { viewModel.selectTag(tag.enName) },
                            text = { Text(tag.name.ifBlank { tag.enName }) },
                        )
                    }
                }
            }

            when {
                state.loading && state.posts.isEmpty() -> LoadingState()
                state.error != null && state.posts.isEmpty() ->
                    ErrorState(state.error!!, onRetry = { viewModel.refresh() })
                state.posts.isEmpty() -> EmptyState("没有找到帖子")
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.loading) {
                            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                        }
                        items(state.posts, key = { it.pid + it.createdAt }) { post ->
                            PostCard(post = post, onClick = { onPostClick(post.pid) })
                        }
                        item {
                            LoadMoreFooter(
                                loading = state.loadingMore,
                                hasMore = state.hasMore,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 帖子卡片（规格 T3.2）。
 */
@Composable
fun PostCard(post: Post, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // 标题行 + 置顶/权限标记
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (post.pinned) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = "置顶",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (post.readRole > 0) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "权限限制",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            // 作者
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = Config.avatarUrl(post.author.avatarUrl, post.author.headImg),
                    contentDescription = post.author.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = post.author.username,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = TimeFormat.relative(post.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))

            // 标签 + 计数
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tagName = post.tag.name.ifBlank { post.tag.enName }
                if (tagName.isNotBlank()) {
                    Text(
                        text = "#" + tagName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "回复 ${post.count.comments} · 顶 ${post.count.PostSupport}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
