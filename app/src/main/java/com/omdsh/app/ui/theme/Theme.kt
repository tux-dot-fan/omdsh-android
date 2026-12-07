package com.omdsh.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 品牌色（取自 omdsh.com 线上实测值）。
 *
 * 网站真正的品牌识别点是 Hero 的青蓝渐变：
 *   - #4FC9C5 青绿  → 品牌强调 / 徽标 / 焦点态
 *   - #0369A1 深蓝  → 交互主色（按钮、链接、选中态）
 *   - #0C4A6E 藏青  → 品牌标题文字
 *
 * 注意：网站自身的 Tailwind `primary` 实际映射的是 Gray 色阶，
 * 所以不能把灰色当品牌色，主按钮用 #0369A1 才够对比度。
 */
object OmdshBrand {
    val Teal = Color(0xFF4FC9C5)
    val TealSoft = Color(0xFF4FD1C5)
    val Blue = Color(0xFF0369A1)
    val Navy = Color(0xFF0C4A6E)

    /** Hero 渐变（亮色）：linear-gradient(135deg, #F0F9FF, #E0F2FE, #F0F9FF) */
    val HeroGradientLight = listOf(
        Color(0xFFF0F9FF),
        Color(0xFFE0F2FE),
        Color(0xFFF0F9FF),
    )

    /** Hero 渐变（暗色）：linear-gradient(135deg, #1A1A2E, #16213E, #0F3460) */
    val HeroGradientDark = listOf(
        Color(0xFF1A1A2E),
        Color(0xFF16213E),
        Color(0xFF0F3460),
    )
}

private val LightColors = lightColorScheme(
    primary = OmdshBrand.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = OmdshBrand.Navy,
    secondary = OmdshBrand.Teal,
    onSecondary = Color(0xFF00363C),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF00363C),
    tertiary = OmdshBrand.Navy,
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFCFE),
    surfaceContainer = Color(0xFFF8FAFC),
    outline = Color(0xFFE5E7EB),
    outlineVariant = Color(0xFFEBEEF2),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    primaryContainer = OmdshBrand.Navy,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = OmdshBrand.TealSoft,
    onSecondary = Color(0xFF00363C),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = OmdshBrand.Teal,
    onTertiary = Color(0xFF00363C),
    background = Color(0xFF1E293B),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF162032),
    surfaceContainer = Color(0xFF1E293B),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1F2937),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

/**
 * 主题之外的语义色（成功、警告、分隔线等），Material3 没有内建。
 */
data class ExtraColors(
    val Success: Color,
    val Warning: Color,
    val TagBg: Color,
    val TagText: Color,
    val TagBorder: Color,
    val Divider: Color,
    val MetaText: Color,
    val MetaFaint: Color,
    val AvatarFallback: Color,
    val AvatarFallbackText: Color,
    /** 头像 fallback 的品牌色盘（背景 + 前景文字成对使用）。 */
    val AvatarPalette: List<Pair<Color, Color>>,
)

private val LocalExtraColors = staticCompositionLocalOf {
    ExtraColors(
        Success = Color(0xFF2E7D32),
        Warning = Color(0xFFF9A825),
        TagBg = Color(0xFFF1F5F9),
        TagText = Color(0xFF4B5563),
        TagBorder = Color(0xFFE2E8F0),
        Divider = Color(0xFFE5E7EB),
        MetaText = Color(0xFF6B7280),
        MetaFaint = Color(0xFF9CA3AF),
        AvatarFallback = Color(0xFFE2E8F0),
        AvatarFallbackText = Color(0xFF64748B),
        AvatarPalette = LIGHT_AVATAR_PALETTE,
    )
}

object OmdshExtraColors {
    val current: ExtraColors
        @Composable get() = LocalExtraColors.current
}

/**
 * 排版层级（对齐网站实测字号，做了原生化收紧）。
 *
 * 网站：正文 16 / 标题 16 / 元数据 12 / 计数 14 / 顶栏 15 / 品牌名 20。
 * 原生端把列表标题提到 titleMedium(16) 并加 SemiBold，比网页更好扫读。
 */

/**
 * 头像 fallback 品牌色盘（亮色）：浅青蓝底 + 深青蓝字。
 *
 * 之前全是纯灰 #E2E8F0，一屏几十个灰圆点，视觉上"很脏"也很廉价。
 * 按 username 哈希稳定取色，同一用户每次都是同一个颜色。
 */
private val LIGHT_AVATAR_PALETTE = listOf(
    Color(0xFFE0F2FE) to Color(0xFF0369A1),
    Color(0xFFCCFBF1) to Color(0xFF0F766E),
    Color(0xFFDBEAFE) to Color(0xFF1D4ED8),
    Color(0xFFE0E7FF) to Color(0xFF4338CA),
    Color(0xFFFEF3C7) to Color(0xFFB45309),
)

private val DARK_AVATAR_PALETTE = listOf(
    Color(0xFF123A52) to Color(0xFF7DD3FC),
    Color(0xFF114B44) to Color(0xFF5EEAD4),
    Color(0xFF1E3A6B) to Color(0xFF93C5FD),
    Color(0xFF2A2F63) to Color(0xFFA5B4FC),
    Color(0xFF4A3417) to Color(0xFFFCD34D),
)

private val OmdshTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

/**
 * 圆角（对齐网站实测：6-12dp 为主，克制）。
 */
private val OmdshShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * 主题（规格 T10.3）：Material3，跟随系统深浅色。
 */
@Composable
fun OmdshTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extra = if (darkTheme) {
        ExtraColors(
            Success = Color(0xFF6BD97A),
            Warning = Color(0xFFFFC94D),
            TagBg = Color(0xFF1F2937),
            TagText = Color(0xFFCBD5E1),
            TagBorder = Color(0xFF374151),
            Divider = Color(0xFF334155),
            MetaText = Color(0xFF94A3B8),
            MetaFaint = Color(0xFF64748B),
            AvatarFallback = Color(0xFF334155),
            AvatarFallbackText = Color(0xFFCBD5E1),
            AvatarPalette = DARK_AVATAR_PALETTE,
        )
    } else {
        ExtraColors(
            Success = Color(0xFF2E7D32),
            Warning = Color(0xFFF9A825),
            TagBg = Color(0xFFF1F5F9),
            TagText = Color(0xFF4B5563),
            TagBorder = Color(0xFFE2E8F0),
            Divider = Color(0xFFE5E7EB),
            MetaText = Color(0xFF6B7280),
            MetaFaint = Color(0xFF9CA3AF),
            AvatarFallback = Color(0xFFE2E8F0),
            AvatarFallbackText = Color(0xFF64748B),
            AvatarPalette = LIGHT_AVATAR_PALETTE,
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OmdshTypography,
            shapes = OmdshShapes,
            content = content,
        )
    }
}
