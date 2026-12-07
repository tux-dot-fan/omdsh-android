package com.omdsh.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omdsh.app.data.AppContainer
import com.omdsh.app.data.local.LoadState
import com.omdsh.app.data.model.HotUser
import com.omdsh.app.data.model.Tag
import com.omdsh.app.data.remote.ApiResult
import com.omdsh.app.data.remote.mapData
import com.omdsh.app.data.remote.TagsResponse
import com.omdsh.app.ui.components.Avatar
import com.omdsh.app.ui.components.ErrorState
import com.omdsh.app.ui.components.LoadingState
import com.omdsh.app.ui.components.OmdshDivider
import com.omdsh.app.ui.components.SectionHeader
import com.omdsh.app.ui.theme.OmdshExtraColors

/**
 * 标签页（规格 T10.2 底部导航第 2 项）。
 *
 * 展示全部标签 + 热门用户；点标签跳回首页并按标签过滤。
 *
 * 视觉：分组标题 + 扁平列表行（图标/名称/描述/数量 + 箭头），
 * 不再给每条套一张灰卡片。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
    container: AppContainer,
    onTagClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    var tags by remember { mutableStateOf<List<Tag>>(emptyList()) }
    var hotUsers by remember { mutableStateOf<List<HotUser>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    // 缓存优先：先吐本地缓存让页面秒开，再后台刷新覆盖。
    LaunchedEffect(Unit) {
        // ---- 标签 ----
        launch {
            container.cachedLoader.load(
                key = "tags",
                serializer = TagsResponse.serializer(),
                fetch = {
                    container.api.tags().mapData { TagsResponse(success = true, tags = it) }
                },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> tags = st.value.tags
                    is LoadState.Error -> if (error == null) error = st.message
                    LoadState.Loading -> Unit
                }
            }
        }
        // ---- 热门用户 ----
        launch {
            container.cachedLoader.loadList(
                key = "hot_users",
                serializer = HotUser.serializer(),
                fetch = { container.api.hotUsers() },
            ).collect { st ->
                when (st) {
                    is LoadState.Data -> hotUsers = st.value
                    is LoadState.Error -> if (error == null) error = st.message
                    LoadState.Loading -> Unit
                }
            }
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // 列表内大标题：省掉冗余 TopAppBar 的 56dp 高度，留白更紧凑。
        // 注意：这里不能用 return@Column 提前返回。Column 的内容 lambda 会被编译成
        // 带 group 标记的 Compose 组，提前 return 会让 group 栈失衡，
        // 触发 IndexOutOfBoundsException（ComposerImpl.exitGroup）。改用 if/else 分支。
        if (loading) {
            LoadingState(Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (error != null) {
                    item { ErrorState(error!!, Modifier.fillMaxWidth()) }
                }

                item {
                    Text(
                        text = "标签",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                    )
                }

                item {
                    SectionHeader(
                        text = "全部分类",
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                    )
                }

                items(tags, key = { it.id }) { tag ->
                    TagRow(tag = tag, onClick = { onTagClick(tag.enName.ifBlank { tag.name }) })
                    OmdshDivider(startOffset = 16.dp)
                }

                item {
                    SectionHeader(
                        text = "热门用户",
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                    )
                }

                items(hotUsers, key = { it.uid }) { u ->
                    HotUserRow(u = u, onClick = { onUserClick(u.username) })
                    OmdshDivider(startOffset = 64.dp)
                }
            }
        }
    }
}

/** 标签行：名称 + 描述 + 帖子数 + 右侧箭头。 */
@Composable
private fun TagRow(tag: Tag, onClick: () -> Unit) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#" + tag.name.ifBlank { tag.enName },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (tag.hot) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Outlined.Whatshot,
                        contentDescription = "热门",
                        // 品牌青 #4FC9C5 在白底上几乎不可见，改用主色
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (tag.desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tag.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.MetaText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = "${tag.count} 帖",
            style = MaterialTheme.typography.labelMedium,
            color = extra.MetaFaint,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = extra.MetaFaint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 热门用户行：头像 + 用户名 + 积分。 */
@Composable
private fun HotUserRow(u: HotUser, onClick: () -> Unit) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            model = com.omdsh.app.core.Config.avatarUrl(u.avatarUrl, u.headImg),
            username = u.username,
            size = 36.dp,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = u.username,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${u.points} 积分",
            style = MaterialTheme.typography.labelMedium,
            color = extra.MetaText,
        )
    }
}
