package com.omdsh.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.omdsh.app.ui.theme.OmdshExtraColors

/**
 * 消息 Tab 的入口页（规格 T8）。
 *
 * 消息分成两类：通知（站内互动）和私信（用户对用户）。这里只做入口，
 * 点进去分别是 NotificationScreen 和 PrivateMsgScreen。
 *
 * 视觉：顶部标题 + 扁平入口行（图标底板 + 标题/副标题 + 箭头），
 * 用分隔线而不是卡片阴影分隔，和列表页保持一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesHomeScreen(
    isLoggedIn: Boolean,
    onLoginRequired: () -> Unit,
    onOpenNotification: () -> Unit,
    onOpenPrivateMsg: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        TopAppBar(
            title = { Text("消息", fontWeight = FontWeight.Bold) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )

        // 不能用 return@Column 提前返回：Column 内容 lambda 里提前 return 会让
        // Compose group 栈失衡，触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。
        // 改成 if/else 分支，保证每一帧的 group 数量一致。
        if (!isLoggedIn) {
            Surface(
                onClick = onLoginRequired,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "登录后查看消息",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "通知和私信都保存在你的账号里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        } else {
            MessageEntryRow(
                icon = Icons.Filled.Notifications,
                title = "通知",
                subtitle = "评论、回复、点赞等互动提醒",
                onClick = onOpenNotification,
            )
            MessageEntryRow(
                icon = Icons.Filled.Chat,
                title = "私信",
                subtitle = "和其他用户一对一聊天",
                onClick = onOpenPrivateMsg,
            )
        }
    }
}

@Composable
private fun MessageEntryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 图标底板：品牌色浅底 + 主色图标
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = extra.MetaText,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = extra.MetaFaint,
            modifier = Modifier.size(20.dp),
        )
    }
}
