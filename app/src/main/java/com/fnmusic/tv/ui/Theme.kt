package com.fnmusic.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object FnColors {
    val Background = Color(0xFF0C0F12)
    val Surface = Color(0xFF161B20)
    val SurfaceElevated = Color(0xFF1D242B)
    val Text = Color(0xFFF5F7FA)
    val Muted = Color(0xFF94A0AC)
    // QQ 音乐标志性翡翠绿为主强调色
    val Emerald = Color(0xFF1ED760)
    val EmeraldDeep = Color(0xFF159E47)
    val EmeraldSoft = Color(0xFF153422)
    val Coral = Color(0xFFFF5C6C)
    val FocusFill = lerp(Emerald, Surface, 0.72f)
    val Teal = Color(0xFF42C9A2)
    val Warning = Color(0xFFE8C36A)
    val Divider = Color(0x1FFFFFFF)
    val CardBorder = Color(0x1AFFFFFF)
}

@Composable
fun FnMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = FnColors.Emerald,
            secondary = FnColors.Teal,
            background = FnColors.Background,
            surface = FnColors.Surface,
            onPrimary = FnColors.Background,
            onSecondary = FnColors.Background,
            onBackground = FnColors.Text,
            onSurface = FnColors.Text,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides FnColors.Text, content = content)
    }
}
