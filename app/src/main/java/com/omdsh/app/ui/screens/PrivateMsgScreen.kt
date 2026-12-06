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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.Conversation
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.ui.components.Avatar
import com.omdsh.app.ui.components.EmptyState
import com.omdsh.app.ui.components.ErrorState
import com.omdsh.app.ui.components.UserPickerSheet
import com.omdsh.app.ui.theme.OmdshExtraColors
import com.omdsh.app.util.TimeFormat

/**
 * 私信模块（规格 T8.4 / T8.5）。
 *
 * 结构参考主流 IM 应用：
 *  - 会话列表页：扁平列表（头像 / 对方 / 最后一条 / 时间 / 未读点）
 *  - 聊天页：左（对方）右（我）分栏气泡，底部固定输入栏
 *
 * 服务端没有"会话"接口，会话由客户端按对方用户名聚合，
 * 详见 PrivateMsgViewModel.buildConversations。
 *
 * ⚠️ 这里的所有 if/else 都必须保持在同一个内容 lambda 内，
 *    不能用 return@Column 提前返回 —— 那会让 Compose group 栈失衡，
 *    直接触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateMsgScreen(
    vm: PrivateMsgViewModel,
    myUsername: String,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(showPicker) {
        if (showPicker) vm.searchCandidates("")
    }

    LaunchedEffect(state.chatError) {
        state.chatError?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearChatError()
        }
    }

    if (showPicker) {
        UserPickerSheet(
            title = "发起私信",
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

    // 有 peer = 聊天页；否则 = 会话列表页。
    // 注意用 if/else 而不是提前 return。
    if (state.peer.isBlank()) {
        ConversationList(
            state = state,
            snackbarHostState = snackbarHostState,
            onBack = onBack,
            onOpenConversation = { vm.openConversation(it) },
            onStartChat = { showPicker = true },
            onRetry = { vm.loadConversations() },
        )
    } else {
        ChatScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            myUsername = myUsername,
            onBack = onBack,
            onDraftChange = vm::setDraft,
            onSend = { vm.send() },
            onBackToList = { vm.closeConversation() },
            onPeerClick = onUserClick,
            onReload = { vm.openConversation(state.peer) },
        )
    }
}

// ============================ 会话列表页 ============================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationList(
    state: PrivateMsgUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartChat: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "私信",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onStartChat) {
                        Icon(Icons.Filled.Edit, contentDescription = "发起私信")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when {
                state.loading && state.conversations.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                state.error != null && state.conversations.isEmpty() -> {
                    ErrorState(message = state.error ?: "加载失败", onRetry = onRetry)
                }

                state.conversations.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        EmptyState(
                            "还没有私信\n点击右上角铅笔图标找人聊天",
                            Modifier.weight(1f),
                        )
                        StartChatButton(onClick = onStartChat)
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(state.conversations, key = { it.peer }) { c ->
                            ConversationRow(
                                conversation = c,
                                onClick = { onOpenConversation(c.peer) },
                            )
                            HorizontalDivider(
                                color = OmdshExtraColors.current.Divider,
                                modifier = Modifier.padding(start = 78.dp),
                            )
                        }
                        item {
                            StartChatButton(onClick = onStartChat)
                        }
                    }
                }
            }
        }
    }
}

/** 列表底部的"发起私信"按钮。 */
@Composable
private fun StartChatButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "找人聊天",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

/** 会话列表行。 */
@Composable
private fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit,
) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            model = Config.avatarUrl(conversation.avatarUrl, conversation.headImg),
            username = conversation.peer,
            size = 44.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.peer,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = TimeFormat.short(conversation.lastAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = extra.MetaFaint,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.lastContent.ifBlank { "（无消息）" },
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.MetaText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conversation.unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

// ============================ 聊天页 ============================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(
    state: PrivateMsgUiState,
    snackbarHostState: SnackbarHostState,
    myUsername: String,
    onBack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onBackToList: () -> Unit,
    onPeerClick: (String) -> Unit,
    onReload: () -> Unit,
) {
    val listState = rememberLazyListState()
    val extra = OmdshExtraColors.current

    // 新消息加载完自动滚到底部
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.scrollToItem(state.messages.size - 1)
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onPeerClick(state.peer) },
                    ) {
                        Avatar(
                            model = Config.avatarUrl(
                                state.peerUser?.avatarUrl.orEmpty(),
                                state.peerUser?.headImg,
                            ),
                            username = state.peer,
                            size = 32.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = state.peer,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "点击查看主页",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.MetaFaint,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToList) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回会话列表",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            ChatComposer(
                draft = state.draft,
                sending = state.sending,
                onDraftChange = onDraftChange,
                onSend = onSend,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                state.loadingMessages && state.messages.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                state.chatError != null && state.messages.isEmpty() -> {
                    ErrorState(
                        message = state.chatError ?: "加载失败",
                        onRetry = onReload,
                    )
                }

                state.messages.isEmpty() -> {
                    EmptyState(
                        "开始你们的第一次对话吧",
                        Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(state.messages, key = { it.id }) { m ->
                            MessageBubble(
                                message = m,
                                mine = m.from?.username.orEmpty() == myUsername,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 底部输入栏。 */
@Composable
private fun ChatComposer(
    draft: String,
    sending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = { Text("发条消息…") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                shape = RoundedCornerShape(20.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
            )
            FilledIconButton(
                onClick = onSend,
                enabled = !sending && draft.isNotBlank(),
                modifier = Modifier.size(48.dp),
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                    )
                }
            }
        }
    }
}

/**
 * 消息气泡。
 *
 * 自己发的在右侧（品牌色气泡），对方发的在左侧（中性色气泡）。
 * 网站的 XPrivateMsgList 也是按 from.username === 我的用户名 来区分方向。
 */
@Composable
private fun MessageBubble(
    message: MessageDTO,
    mine: Boolean,
) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) {
            Avatar(
                model = Config.avatarUrl(
                    message.from?.avatarUrl.orEmpty(),
                    message.from?.headImg,
                ),
                username = message.from?.username.orEmpty(),
                size = 32.dp,
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 260.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (mine) 16.dp else 4.dp,
                    bottomEnd = if (mine) 4.dp else 16.dp,
                ),
                color = if (mine) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (mine) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = TimeFormat.short(message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = extra.MetaFaint,
            )
        }
    }
}
