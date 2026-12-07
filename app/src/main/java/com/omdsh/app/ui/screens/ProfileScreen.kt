package com.omdsh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.omdsh.app.util.HtmlEntities
import com.omdsh.app.ui.components.OmdshDivider
import com.omdsh.app.util.TimeFormat

/**
 * 「我的」页 / 用户主页（规格 T7.1 / T7.3）。
 *
 * 顶部是用户资料 + 积分 + 签到，下面四个 Tab：发帖 / 评论 / 收藏 / 积分记录。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    vm: ProfileViewModel,
    isSelf: Boolean,
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onSettings: () -> Unit = {},
    onEditPost: (String) -> Unit = {},
    /** 给别人发私信（自己的主页不显示）。 */
    onSendMessage: ((String) -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()

    // 提到顶层：LazyColumn 的 item lambda 不是 inline 的，
    // 直接在 item 里引用可空参数会解析不到。
    val sendMessage = onSendMessage

    // 签到提示：必须真的显示出来。之前只是 clearToast()，用户点了完全没反应。
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.toast) {
        state.toast?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // 顶栏自己用 statusBarsPadding()，所以 Scaffold 不再重复消费 inset
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        TopAppBar(
            title = {
                Text(
                    if (isSelf) "我的" else (state.profile?.username ?: "用户主页"),
                    fontWeight = FontWeight.Bold,
                )
            },
            actions = {
                if (isSelf) {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "设置")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )

        // 不能用 return@Column 提前返回：Column 内容 lambda 里提前 return 会让
        // Compose group 栈失衡，触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。
        // 改成 if/else 分支，保证每一帧的 group 数量一致。
        val profile = state.profile
        when {
            state.loading && profile == null -> {
                com.omdsh.app.ui.components.LoadingState(Modifier.weight(1f))
            }
            state.error != null && profile == null -> {
                com.omdsh.app.ui.components.ErrorState(
                    state.error!!,
                    modifier = Modifier.weight(1f),
                    onRetry = { vm.load() },
                )
            }
            else -> {
                ProfileContent(
                    modifier = Modifier.weight(1f),
                    state = state,
                    profile = profile,
                    isSelf = isSelf,
                    onPostClick = onPostClick,
                    onUserClick = onUserClick,
                    onEditPost = onEditPost,
                    onSendMessage = sendMessage,
                    vm = vm,
                )
            }
        }
    }
    }
}

@Composable
private fun ProfileContent(
    modifier: Modifier = Modifier,
    state: com.omdsh.app.ui.screens.ProfileUiState,
    profile: com.omdsh.app.data.model.UserDetail?,
    isSelf: Boolean,
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onEditPost: (String) -> Unit,
    /** 给别人发私信（自己的主页不显示）。 */
    onSendMessage: ((String) -> Unit)?,
    vm: ProfileViewModel,
) {
        LazyColumn(modifier = modifier.fillMaxSize()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.omdsh.app.ui.components.Avatar(
                                model = Config.avatarUrl(profile?.avatarUrl.orEmpty(), profile?.headImg),
                                username = profile?.username.orEmpty(),
                                size = 60.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.username.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Lv${profile?.level ?: 1} · ${profile?.role ?: "USER"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!profile?.signature.isNullOrBlank()) {
                                    Text(
                                        text = profile!!.signature!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // 统计：发帖 / 评论 / 收藏 / 积分
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surface)
                                // 加 1dp 描边，否则白卡贴在浅灰底上看不出边界
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                                .padding(vertical = 14.dp),
                        ) {
                            // 四等分（weight），而不是 SpaceEvenly：
                            // 数字变多位数时 SpaceEvenly 会挤在一起
                            StatCell("发帖", profile?.postCount ?: 0, Modifier.weight(1f))
                            StatCell("评论", profile?.commentCount ?: 0, Modifier.weight(1f))
                            StatCell("收藏", profile?.count?.fav ?: 0, Modifier.weight(1f))
                            StatCell("积分", profile?.point ?: 0, Modifier.weight(1f))
                        }

                        // 给他人主页时提供「发私信」入口（网站同款）
                        if (!isSelf && onSendMessage != null) {
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val target = profile?.username.orEmpty()
                                    if (target.isNotBlank()) onSendMessage(target)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    Icons.Filled.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("发私信")
                            }
                        }

                        if (isSelf) {
                            Spacer(Modifier.height(12.dp))
                            // 签到是次要操作，改成 OutlinedButton，不再用实心主按钮抢焦点
                            OutlinedButton(
                                onClick = { vm.signIn() },
                                enabled = !state.signing,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.signing) "签到中…" else "每日签到")
                            }
                        }
                    }
            }

            item {
                OmdshDivider(startOffset = 0.dp)
                ScrollableTabRow(
                    selectedTabIndex = state.tab,
                    edgePadding = 8.dp,
                ) {
                    listOf("发帖", "评论", "收藏", "积分").forEachIndexed { idx, label ->
                        Tab(
                            selected = state.tab == idx,
                            onClick = { vm.selectTab(idx) },
                            text = { Text(label) },
                        )
                    }
                }
            }

            if (state.listError != null) {
                item {
                    com.omdsh.app.ui.components.ErrorBox(state.listError!!)
                }
            }

            when (state.tab) {
                0 -> items(state.posts, key = { it.pid + it.createdAt }) { post ->
                    SimplePostRow(post, onPostClick, onUserClick, onEditPost, isSelf)
                    OmdshDivider(startOffset = 16.dp)
                }
                1 -> items(state.comments, key = { it.cid }) { c ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { c.post?.pid?.let(onPostClick) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = c.content,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "于《${c.post?.title.orEmpty()}》 · ${TimeFormat.relative(c.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                2 -> items(state.favorites, key = { it.pid + it.createdAt }) { post ->
                    SimplePostRow(post, onPostClick, onUserClick, onEditPost, isSelf)
                    OmdshDivider(startOffset = 16.dp)
                }
                3 -> items(state.points, key = { it.createdAt + it.point }) { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.reason, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = TimeFormat.absolute(p.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = (if (p.point >= 0) "+" else "") + p.point,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (p.point >= 0) {
                                com.omdsh.app.ui.theme.OmdshExtraColors.current.Success
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                }
            }

            if (state.listLoading) {
                item { com.omdsh.app.ui.components.LoadMoreFooter(loading = true, hasMore = true) }
            }
        }
}

@Composable
private fun StatCell(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 个人主页 / 用户主页里的帖子行（比列表页更紧凑）。 */
@Composable
private fun SimplePostRow(
    post: Post,
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onEditPost: (String) -> Unit,
    isSelf: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPostClick(post.pid) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = HtmlEntities.decode(post.title),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${post.author.username} · ${TimeFormat.relative(post.createdAt)} · 回复 ${post.count.comments}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isSelf) {
            IconButton(onClick = { onEditPost(post.pid) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "编辑",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
