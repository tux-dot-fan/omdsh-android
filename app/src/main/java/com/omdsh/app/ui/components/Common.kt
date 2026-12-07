package com.omdsh.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.omdsh.app.ui.theme.OmdshExtraColors

/**
 * 头像。
 *
 * 线上头像经常是空的（avatarUrl 是 sha256 hash，不是 URL），
 * 所以必须有一个像样的 fallback —— 圆形底色 + 首字母，
 * 而不是之前那种留白（那正是"界面很丑"的主要来源）。
 *
 * 绘制顺序很重要：fallback 先画（在下层），图片后画（在上层），
 * 有图就盖住 fallback，没图就露出首字母。
 */
@Composable
fun Avatar(
    model: Any?,
    username: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val extra = OmdshExtraColors.current
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }

    // fallback 底色按 username 哈希从品牌色盘稳定取色：
    // 同一用户每次渲染都是同一个颜色，一屏灰点变成有节奏的品牌色点。
    val (fallbackBg, fallbackFg) = remember(username) {
        val palette = extra.AvatarPalette
        if (palette.isEmpty()) {
            extra.AvatarFallback to extra.AvatarFallbackText
        } else {
            val h = username.fold(0) { acc, c -> (acc * 31 + c.code) and 0x7FFFFFFF }
            palette[h % palette.size]
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        // 下层：fallback 底色 + 首字母
        Box(
            modifier = Modifier
                .size(size)
                .background(fallbackBg, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = username.take(1).uppercase().ifBlank { "?" },
                color = fallbackFg,
                fontWeight = FontWeight.Bold,
                // 稳定映射，避免 60dp 头像算出 22.8sp 这种奇怪字号
                fontSize = when {
                    size.value >= 56f -> 22.sp
                    size.value >= 44f -> 18.sp
                    size.value >= 36f -> 15.sp
                    else -> 13.sp
                },
            )
        }

        // 上层：真实头像
        if (model != null) {
            // 关键性能点 1：remember 住 ImageRequest。
            // ImageRequest 没有实现 equals，每次重组 new 一个新对象，
            // Coil 会当成新请求重新走一遍（解码 + 缓存查询），
            // 列表滚动时这是实打实的掉帧来源。
            // 只在 (model, 尺寸) 变化时才重建。
            val ctx = LocalContext.current
            val request = remember(model, sizePx) {
                ImageRequest.Builder(ctx)
                    .data(model)
                    // 关键性能点 2：限制解码尺寸到头像实际大小，
                    // 否则 Coil 会按原图分辨率解码，40dp 的头像拖垮列表滚动
                    .size(sizePx.toInt())
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = username,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        }
    }
}

/**
 * 标签 chip。
 *
 * 网站上是浅灰底 + 6dp 圆角的小 chip（#F9FAFB / #6B7280）。
 * 这里保持克制的中性色，不给每个分类分配随机高饱和色。
 */
@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val extra = OmdshExtraColors.current
    val chipModifier = modifier
        .clip(RoundedCornerShape(8.dp))
        .background(extra.TagBg)
        .border(1.dp, extra.TagBorder, RoundedCornerShape(8.dp))
        .then(
            if (onClick != null) {
                Modifier.clickable(onClick = onClick)
            } else {
                Modifier
            },
        )
        .padding(horizontal = 8.dp, vertical = 3.dp)

    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = extra.TagText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = chipModifier,
    )
}

/** 带 # 前缀的分类 chip。 */
@Composable
fun CategoryChip(
    tagName: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    TagChip(text = "#$tagName", modifier = modifier, onClick = onClick)
}

/**
 * 元数据项：一个小图标 + 文字。
 * 网站用的是 12dp 灰色弱化元数据。
 */
@Composable
fun MetaItem(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = tint ?: extra.MetaFaint,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint ?: extra.MetaFaint,
            maxLines = 1,
        )
    }
}

/**
 * 元数据流：标签 + 作者 + 浏览量 + 时间，自动换行。
 *
 * 用 FlowRow 而不是 Row，因为小屏上 4 个元素挤不下会溢出。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetaFlowRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        content()
    }
}

/**
 * 计数徽章（回复数 / 顶数）。
 *
 * 网站上是浅灰底 + 6dp 圆角的小按钮，图标和数字间距 6dp。
 */
@Composable
fun CountBadge(
    icon: ImageVector,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val extra = OmdshExtraColors.current
    Row(
        modifier = modifier.padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = extra.MetaFaint,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = extra.MetaText,
        )
    }
}

/** 区块标题（分组小标题）。 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/**
 * 统一分隔线。
 *
 * 网站风格是「细分隔线 + 内缩」，不是满宽实线，也不是卡片阴影。
 * startOffset 让分隔线与列表文字左边界对齐，视觉更整齐。
 */
@Composable
fun OmdshDivider(
    modifier: Modifier = Modifier,
    startOffset: Dp = 16.dp,
    color: Color? = null,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startOffset),
        thickness = 1.dp,
        color = color ?: OmdshExtraColors.current.Divider,
    )
}
