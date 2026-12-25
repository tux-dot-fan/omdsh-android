package com.omdsh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.Comment
import com.omdsh.app.ui.components.ErrorState
import com.omdsh.app.ui.components.LoadingState
import com.omdsh.app.ui.components.MarkdownText
import com.omdsh.app.util.HtmlEntities
import com.omdsh.app.util.TimeFormat

/**
 * 帖子详情页（规格 T4.2 / T4.3 / T4.6 / T4.8）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    postId: String,
    viewModel: PostDetailViewModel,
    isLoggedIn: Boolean,
    onBack: () -> Unit,
    onLoginRequired: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var commentText by remember { mutableStateOf("") }
    var showMentionPicker by remember { mutableStateOf(false) }
    var showPayDialog by remember { mutableStateOf(false) }

    LaunchedEffect(postId) { viewModel.load(postId) }

    LaunchedEffect(state.toast) {
        state.toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    val post = state.post

    // @提及：打开用户选择面板。服务端没有用户搜索接口，
    // 候选由热门用户 + 帖子作者聚合而来。
    if (showMentionPicker) {
        com.omdsh.app.ui.components.UserPickerSheet(
            title = "选择要 @ 的用户",
            candidates = state.candidates,
            loading = state.candidatesLoading,
            onSearch = viewModel::searchCandidates,
            onPick = { u ->
                showMentionPicker = false
                // 网站端的 @ 格式：[@用户名](/member/用户名)
                commentText += "[@${u.username}](/member/${u.username}) "
            },
            onDismiss = { showMentionPicker = false },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        post?.title?.take(20) ?: "帖子详情",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (post != null) {
                        IconButton(onClick = {
                            if (isLoggedIn) viewModel.toggleSupport() else onLoginRequired()
                        }) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = "顶帖",
                                tint = if (post.support) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = {
                            if (isLoggedIn) viewModel.toggleFavorite() else onLoginRequired()
                        }) {
                            Icon(
                                if (post.fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "收藏",
                                tint = if (post.fav) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            if (post != null) {
                CommentInputBar(
                    value = commentText,
                    onValueChange = { commentText = it },
                    sending = state.postingComment,
                    onSend = {
                        if (isLoggedIn) {
                            viewModel.postComment(commentText)
                            commentText = ""
                        } else {
                            onLoginRequired()
                        }
                    },
                    onMention = { showMentionPicker = true },
                )
            }
        },
    ) { padding ->
        when {
            state.loading && post == null -> LoadingState(Modifier.padding(padding))
            state.error != null && post == null ->
                ErrorState(state.error!!, Modifier.padding(padding)) { viewModel.load(postId) }
            post == null -> LoadingState(Modifier.padding(padding))
            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(listState, state.comments.size) {
                    androidx.compose.runtime.snapshotFlow {
                        listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                    }.collect { last ->
                        if (last != null && last >= state.comments.size - 2 && state.hasMoreComments) {
                            viewModel.loadMoreComments()
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 标题 + 标签
                    item {
                        Column {
                            Text(
                                HtmlEntities.decode(post.title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.omdsh.app.ui.components.Avatar(
                                    model = Config.avatarUrl(post.author.avatarUrl, post.author.headImg),
                                    username = post.author.username,
                                    size = 32.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.clickable { onUserClick(post.author.username) }) {
                                    Text(
                                        post.author.username,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        TimeFormat.relative(post.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "浏览 ${post.viewCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            val tagName = post.tag.name.ifBlank { post.tag.enName }
                            if (tagName.isNotBlank()) {
                                com.omdsh.app.ui.components.CategoryChip(tagName)
                            }
                        }
                    }

                    // 正文 Markdown
                    item {
                        MarkdownText(markdown = post.content.orEmpty())
                    }

                    // 权限不足提示（T4.7）
                    if (post.readRole > 0) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.secondaryContainer,
                                        MaterialTheme.shapes.small,
                                    )
                                    .padding(12.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "本帖需要 Lv${post.readRole} 及以上权限查看",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    // 付费隐藏段落（T4.8）
                    if (post.hide) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.shapes.small,
                                    )
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "以下内容需要解锁（消耗 ${post.payPoint} 积分）",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    if (isLoggedIn) showPayDialog = true else onLoginRequired()
                                }) {
                                    Text("解锁")
                                }
                            }
                        }
                    }

                    item { HorizontalDivider() }

                    item {
                        Text(
                            "评论 (${state.commentTotal})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (state.comments.isEmpty()) {
                        item {
                            Text(
                                "还没有评论，来说点什么吧",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    items(state.comments, key = { it.cid }) { comment ->
                        CommentItem(
                            comment = comment,
                            loggedIn = isLoggedIn,
                            onUserClick = { onUserClick(comment.author.username) },
                            onLike = { viewModel.toggleCommentLike(comment.cid, true) },
                            onDislike = { viewModel.toggleCommentLike(comment.cid, false) },
                        )
                    }

                    if (state.hasMoreComments) {
                        item {
                            TextButton(
                                onClick = { viewModel.loadMoreComments() },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("加载更多评论") }
                        }
                    }
                }
            }
        }
    }

    // 解锁二次确认（T4.8）
    if (showPayDialog && post != null) {
        AlertDialog(
            onDismissRequest = { showPayDialog = false },
            title = { Text("解锁隐藏内容") },
            text = { Text("将消耗 ${post.payPoint} 积分解锁剩余内容，确认继续？") },
            confirmButton = {
                TextButton(onClick = {
                    showPayDialog = false
                    viewModel.payToUnlock()
                }) { Text("确认解锁") }
            },
            dismissButton = {
                TextButton(onClick = { showPayDialog = false }) { Text("取消") }
            },
        )
    }
}

/**
 * 评论项（规格 T4.3）。
 */
@Composable
fun CommentItem(
    comment: Comment,
    loggedIn: Boolean,
    onUserClick: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "#${comment.floor}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            com.omdsh.app.ui.components.Avatar(
                model = Config.avatarUrl(comment.author.avatarUrl, comment.author.headImg),
                username = comment.author.username,
                size = 22.dp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                comment.author.username,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { onUserClick() },
            )
            Spacer(Modifier.weight(1f))
            Text(
                TimeFormat.relative(comment.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        MarkdownText(markdown = comment.content, modifier = Modifier.padding(start = 30.dp))
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 26.dp),
        ) {
            IconButton(onClick = { if (loggedIn) onLike() }, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.ThumbUp,
                    contentDescription = "点赞",
                    modifier = Modifier.size(16.dp),
                    tint = if (comment.like) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${comment.likeCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = { if (loggedIn) onDislike() }, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.ThumbDown,
                    contentDescription = "点踩",
                    modifier = Modifier.size(16.dp),
                    tint = if (comment.dislike) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${comment.dislikeCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
    }
}

/**
 * 底部评论输入栏（规格 T4.5）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onMention: () -> Unit,
) {
    Surface {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("说点什么…") },
                maxLines = 4,
            )
            Spacer(Modifier.width(4.dp))
            // @ 按钮：图标 + 文案，明确这是"选人提及"而不是打字
            TextButton(onClick = onMention) {
                Icon(
                    Icons.Filled.AlternateEmail,
                    contentDescription = "提及用户",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("提及")
            }
            Spacer(Modifier.width(4.dp))
            // 发送按钮：之前误用了 PushPin（图钉）图标，语义完全不对，
            // 改成纸飞机 Send 图标 + "发送" 文案，和旁边的"提及"按钮保持一致。
            TextButton(onClick = onSend, enabled = !sending) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("发送")
                }
            }
        }
    }
}
