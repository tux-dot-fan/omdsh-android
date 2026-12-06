package com.omdsh.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF3D5AFE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Color(0xFF00A0B0),
    onSecondary = Color.White,
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF1A1A1A),
    surface = Color.White,
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFF0F0F5),
    onSurfaceVariant = Color(0xFF5A5A6E),
    error = Color(0xFFD32F2F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8C9EFF),
    onPrimary = Color(0xFF0B1B6B),
    primaryContainer = Color(0xFF2A3F9E),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFF4DD0E1),
    onSecondary = Color(0xFF00363C),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF2A2A2E),
    onSurfaceVariant = Color(0xFFB9B9C4),
    error = Color(0xFFFF6E6E),
)

/**
 * 主题之外的语义色（成功、警告等），Material3 没有内建。
 */
data class ExtraColors(
    val Success: Color,
    val Warning: Color,
    val TagBg: Color,
    val TagText: Color,
)

private val LocalExtraColors = staticCompositionLocalOf {
    ExtraColors(
        Success = Color(0xFF2E7D32),
        Warning = Color(0xFFF9A825),
        TagBg = Color(0xFFE8EAF6),
        TagText = Color(0xFF3949AB),
    )
}

object OmdshExtraColors {
    val current: ExtraColors
        @Composable get() = LocalExtraColors.current
}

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
            TagBg = Color(0xFF2B2F55),
            TagText = Color(0xFFB9C0FF),
        )
    } else {
        ExtraColors(
            Success = Color(0xFF2E7D32),
            Warning = Color(0xFFF9A825),
            TagBg = Color(0xFFE8EAF6),
            TagText = Color(0xFF3949AB),
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
