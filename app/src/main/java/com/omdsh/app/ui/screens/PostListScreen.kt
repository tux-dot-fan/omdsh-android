package com.omdsh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh

import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow

import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text

import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.Post
import com.omdsh.app.ui.components.Avatar
import com.omdsh.app.ui.components.CategoryChip
import com.omdsh.app.ui.components.CountBadge
import com.omdsh.app.ui.components.EmptyState
import com.omdsh.app.ui.components.ErrorState
import com.omdsh.app.ui.components.LoadMoreFooter
import com.omdsh.app.ui.components.LoadingState
import com.omdsh.app.ui.components.OmdshDivider
import com.omdsh.app.ui.theme.OmdshExtraColors
import com.omdsh.app.util.HtmlEntities
import com.omdsh.app.util.TimeFormat

/**
 * 帖子列表页（规格 T3.1 / T3.3）。
 *
 * 视觉方向对齐 omdsh.com：扁平列表 + 1px 分隔线 + 左侧 40dp 头像，
 * 不给每一条套卡片阴影（这是原生端和网页端最大的观感差异来源）。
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Oh My DSH",
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refresh(manual = true) },
                        enabled = !state.refreshing,
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        floatingActionButton = {
            if (onCreatePost != null) {
                SmallFloatingActionButton(
                    onClick = onCreatePost,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                    ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "发帖")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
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
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                trailingIcon = {
                    Text(
                        "搜索",
                        modifier = Modifier
                            .clickable { viewModel.search() }
                            .padding(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )

            // 标签横向 Tab（T3.1）
            if (state.tags.isNotEmpty()) {
                ScrollableTabRow(
                    selectedTabIndex = state.tags.indexOfFirst { it.enName == state.selectedTag }
                        .let { if (it < 0) 0 else it },
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    state.tags.forEach { tag ->
                        Tab(
                            selected = tag.enName == state.selectedTag,
                            onClick = { viewModel.selectTag(tag.enName) },
                            text = {
                                Text(
                                    tag.name.ifBlank { tag.enName },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                        )
                    }
                }
            }

            // 顶部进度条：固定在列表上方，不随列表滚动消失。
            // 手动刷新 / 后台静默刷新时都显示，让用户明确知道"正在刷新"。
            if (state.loading || state.refreshing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            // 错误条：即使列表已有内容也要显示，否则"刷新失败"看起来像"没刷新"
            if (state.error != null && state.posts.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.error!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = { viewModel.refresh(manual = true) }) {
                            Text("重试", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }

            when {
                state.loading && state.posts.isEmpty() -> LoadingState()
                state.error != null && state.posts.isEmpty() ->
                    ErrorState(state.error!!, onRetry = { viewModel.refresh(manual = true) })
                state.posts.isEmpty() -> EmptyState("没有找到帖子")
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        items(state.posts, key = { it.pid + it.createdAt }) { post ->
                            PostRow(post = post, onClick = { onPostClick(post.pid) })
                            OmdshDivider(startOffset = 68.dp)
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
 * 帖子列表项。
 *
 * 结构（对齐网站实测）：
 *   [头像 40dp] [标题行 + 元数据行]          [回复数]
 *  - 标题 16sp / SemiBold，最多 2 行
 *  - 元数据 12sp 弱化灰：#标签 · 作者 · 浏览量 · 时间
 *  - 项之间 1px 分隔线，不用卡片阴影
 */
@Composable
fun PostRow(post: Post, onClick: () -> Unit) {
    val extra = OmdshExtraColors.current
    val tagName = post.tag.name.ifBlank { post.tag.enName }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // 左：头像
            Avatar(
                model = Config.avatarUrl(post.author.avatarUrl, post.author.headImg),
                username = post.author.username,
                size = 40.dp,
            )

            Spacer(Modifier.width(12.dp))

            // 中：标题 + 元数据
            Column(modifier = Modifier.weight(1f)) {
                // 标题行
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 固定 18dp 的图标槽：置顶/加锁图标放进槽里，
                    // 这样普通帖和置顶帖的标题左边界完全对齐，不会左右跳动
                    Box(
                        modifier = Modifier.size(18.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (post.pinned) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = "置顶",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                        } else if (post.readRole > 0) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "权限限制",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    if (post.pinned || post.readRole > 0) {
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = HtmlEntities.decode(post.title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        // fill=false：长标题换行而不是横向挤压，
                        // 否则列表项的左缩进会随标题长度抖动
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                Spacer(Modifier.height(4.dp))

                // 元数据行：固定单行，不再用 FlowRow 自动换行。
                // 之前 FlowRow 在小屏会折行，导致每行行高不一致、列表参差不齐。
                // 现在标签 + "作者 · 浏览 · 时间" 固定一行，右侧省略号截断。
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (tagName.isNotBlank()) {
                        CategoryChip(tagName)
                    }
                    Text(
                        text = buildString {
                            append(post.author.username)
                            append(" · ")
                            append(post.viewCount)
                            append(" 次浏览 · ")
                            append(TimeFormat.short(post.createdAt))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.MetaText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }

            // 右：回复数（始终显示，包括 0），
            // 否则有评论/没评论的帖子右列参差不齐，扫读时很难对齐。
            Spacer(Modifier.width(8.dp))
            CountBadge(
                icon = Icons.Outlined.ChatBubbleOutline,
                count = post.count.comments,
            )
        }
    }
}
