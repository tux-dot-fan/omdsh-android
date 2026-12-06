package com.omdsh.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
                .background(extra.AvatarFallback, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = username.take(1).uppercase().ifBlank { "?" },
                color = extra.AvatarFallbackText,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp,
            )
        }

        // 上层：真实头像
        if (model != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(model)
                    // 关键性能点：限制解码尺寸到头像实际大小，
                    // 否则 Coil 会按原图分辨率解码，40dp 的头像拖垮列表滚动
                    .size(sizePx.toInt())
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build(),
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
        .clip(RoundedCornerShape(6.dp))
        .background(extra.TagBg)
        .then(
            if (onClick != null) {
                Modifier.clickable(onClick = onClick)
            } else {
                Modifier
            },
        )
        .padding(horizontal = 6.dp, vertical = 2.dp)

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
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(extra.TagBg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = extra.MetaText,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge,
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
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}
