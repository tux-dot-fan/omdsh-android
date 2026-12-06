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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.ui.components.Avatar
import com.omdsh.app.ui.components.EmptyState
import com.omdsh.app.ui.components.UserPickerSheet
import com.omdsh.app.util.TimeFormat

/**
 * 私信页（规格 T8.4 / T8.5）。
 *
 * 交互说明：
 *  - 服务端没有用户搜索接口（实测 2026-12-06），
 *    所以提供「选择用户开始聊天」按钮，候选由热门用户 + 帖子作者聚合而来。
 *  - 同时保留手输用户名，用于搜不到的人。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateMsgScreen(
    vm: PrivateMsgViewModel,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var peerInput by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearError()
        }
    }

    // 打开选人面板时先拉一次热门用户
    LaunchedEffect(showPicker) {
        if (showPicker) vm.searchCandidates("")
    }

    if (showPicker) {
        UserPickerSheet(
            title = "选择聊天对象",
            candidates = state.candidates,
            loading = state.candidatesLoading,
            onSearch = vm::searchCandidates,
            onPick = { u ->
                showPicker = false
                vm.openConversation(u.username)
            },
            onDismiss = { showPicker = false },
        )
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.peer.isBlank()) "私信" else "与 ${state.peer}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding(),
        ) {
            // 顶部：找用户开聊
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                OutlinedButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Filled.PersonSearch,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.peer.isBlank()) "选择用户开始聊天" else "换个人聊天")
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = peerInput,
                        onValueChange = { peerInput = it },
                        label = { Text("或直接输入对方用户名") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val name = peerInput.trim()
                            if (name.isNotEmpty()) {
                                vm.openConversation(name)
                                peerInput = ""
                            }
                        },
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = "打开会话")
                    }
                }
            }

            // 会话列表（服务端接口不稳，失败时只提示不阻断）
            if (state.conversations.isNotEmpty()) {
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(state.conversations, key = { it.id }) { c ->
                        val peer = c.from?.username.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.openConversation(peer) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(
                                model = Config.avatarUrl(c.from?.avatarUrl.orEmpty(), c.from?.headImg),
                                username = peer,
                                size = 32.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = c.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 当前会话
            if (state.peer.isNotBlank()) {
                if (state.loading && state.messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.messages, key = { it.id }) { m ->
                            MessageBubble(m)
                        }
                    }
                }

                // 输入框
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.draft,
                        onValueChange = vm::setDraft,
                        placeholder = { Text("说点什么…") },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { vm.send() },
                        enabled = !state.sending && state.draft.isNotBlank(),
                    ) {
                        if (state.sending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Filled.Send, contentDescription = "发送")
                        }
                    }
                }
            } else {
                EmptyState(
                    "点击上方「选择用户开始聊天」，或直接输入对方用户名",
                    Modifier.weight(1f),
                )
            }
        }
    }
}

/** 私信气泡。 */
@Composable
private fun MessageBubble(msg: MessageDTO) {
    // 演示阶段无法可靠区分「我发的」和「对方发的」，统一左对齐显示
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = msg.from?.username.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = msg.content, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = TimeFormat.absolute(msg.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
