package com.omdsh.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.omdsh.app.core.Config
import com.omdsh.app.data.model.UserCandidate
import com.omdsh.app.ui.theme.OmdshExtraColors
import kotlinx.coroutines.delay

/**
 * 用户选择器（BottomSheet）。
 *
 * 用途：
 *  - 私信页「找用户聊天」→ 选人后直接开聊
 *  - 评论框 @ 提及 → 选人后插入 `[@用户名](/member/用户名)`
 *
 * ⚠️ 服务端没有用户搜索接口，所以候选来自客户端聚合：
 * 热门用户 + 帖子作者 + 精确用户名匹配。详见 UserSearchService。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserPickerSheet(
    title: String,
    candidates: List<UserCandidate>,
    loading: Boolean,
    onSearch: (String) -> Unit,
    onPick: (UserCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyword by remember { mutableStateOf("") }

    // 输入防抖，避免每敲一个字就打一次网
    LaunchedEffect(keyword) {
        if (keyword.isEmpty()) {
            onSearch("")
        } else {
            delay(300)
            onSearch(keyword)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("输入用户名搜索") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
            )

            Spacer(Modifier.height(12.dp))

            when {
                loading && candidates.isEmpty() -> {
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
                }

                candidates.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (keyword.isBlank()) "没有找到用户" else "没有匹配的用户",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OmdshExtraColors.current.MetaText,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(candidates, key = { it.username }) { u ->
                            UserPickerRow(u) { onPick(u) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UserPickerRow(
    user: UserCandidate,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            model = Config.avatarUrl(user.avatarUrl, user.headImg),
            username = user.username,
            size = 36.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.username,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.points > 0) {
                Text(
                    text = "${user.points} 积分",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmdshExtraColors.current.MetaFaint,
                )
            }
        }
    }
}
