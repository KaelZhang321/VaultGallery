package com.vaultgallery.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.vaultgallery.app.data.ThemeMode

// Core brand tokens aligned with "Android 视频播放器产品设计方案" Section 4.1
val SkyAccent = Color(0xFF8375FF)      // Primary brand purple-blue accent (Dark)
val IndigoGlow = Color(0xFF6756D8)     // Button emphasis purple-indigo
val InfoCyan = Color(0xFF5AC8FA)       // Information / cloud streaming tint
val EmeraldSynced = Color(0xFF49C98D)  // Success / synced tint
val AmberWarning = Color(0xFFF5B041)   // Warning / reclaimable space tint
val RoseDanger = Color(0xFFFF6B72)     // Danger / destructive tint
val GlassBorder = Color(0x2EFFFFFF)

@Immutable
data class VaultExtendedColors(
    val isDark: Boolean,
    val backdropBase: Color,
    val backdropGlowStart: Color,
    val backdropGlowMid: Color,
    val cardSurface: Color,
    val cardInnerSurface: Color,
    val cardBorder: Color,
    val dockSurface: Color,
    val dockBorder: Color,
    val selectionTopBarSurface: Color,
    val thumbnailPlaceholder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val buttonPrimary: Color,
    val info: Color,
    val synced: Color,
    val warning: Color,
    val danger: Color,
)

private val DarkExtendedColors = VaultExtendedColors(
    isDark = true,
    backdropBase = Color(0xFF0B0D12),
    backdropGlowStart = Color(0xFF8375FF).copy(alpha = 0.14f),
    backdropGlowMid = Color(0xFF5AC8FA).copy(alpha = 0.05f),
    cardSurface = Color(0xFF141821),
    cardInnerSurface = Color(0xFF1C2230),
    cardBorder = Color(0xFF293142),
    dockSurface = Color(0xF2141821),
    dockBorder = Color(0xFF293142),
    selectionTopBarSurface = Color(0xFF1C2230),
    thumbnailPlaceholder = Color(0xFF1C2230),
    textPrimary = Color(0xFFF5F7FB),
    textSecondary = Color(0xFFA7AFBF),
    accent = Color(0xFF8375FF),
    buttonPrimary = Color(0xFF6756D8),
    info = Color(0xFF5AC8FA),
    synced = Color(0xFF49C98D),
    warning = Color(0xFFF5B041),
    danger = Color(0xFFFF6B72),
)

private val LightExtendedColors = VaultExtendedColors(
    isDark = false,
    backdropBase = Color(0xFFF6F7FB),
    backdropGlowStart = Color(0xFF5446C6).copy(alpha = 0.09f),
    backdropGlowMid = Color(0xFF5AC8FA).copy(alpha = 0.05f),
    cardSurface = Color(0xFFFFFFFF),
    cardInnerSurface = Color(0xFFF0F2F8),
    cardBorder = Color(0xFFDFE3EB),
    dockSurface = Color(0xF5FFFFFF),
    dockBorder = Color(0xFFDFE3EB),
    selectionTopBarSurface = Color(0xFFE9E7FA),
    thumbnailPlaceholder = Color(0xFFE7EAF2),
    textPrimary = Color(0xFF171A22),
    textSecondary = Color(0xFF596273),
    accent = Color(0xFF5446C6),
    buttonPrimary = Color(0xFF5446C6),
    info = Color(0xFF0284C7),
    synced = Color(0xFF1E9E66),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
)

private val VaultDarkColorScheme = darkColorScheme(
    primary = Color(0xFF8375FF),
    onPrimary = Color(0xFF0F0B29),
    primaryContainer = Color(0xFF2B2459),
    onPrimaryContainer = Color(0xFFE9E6FF),
    secondary = Color(0xFF5AC8FA),
    onSecondary = Color(0xFF031F2B),
    tertiary = Color(0xFF49C98D),
    background = Color(0xFF0B0D12),
    onBackground = Color(0xFFF5F7FB),
    surface = Color(0xFF141821),
    onSurface = Color(0xFFF5F7FB),
    surfaceVariant = Color(0xFF1C2230),
    onSurfaceVariant = Color(0xFFA7AFBF),
    outline = Color(0xFF3A445C),
    outlineVariant = Color(0xFF293142),
    error = Color(0xFFFF6B72),
    onError = Color(0xFF2E070A),
)

private val VaultLightColorScheme = lightColorScheme(
    primary = Color(0xFF5446C6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE7FF),
    onPrimaryContainer = Color(0xFF23196B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF1E9E66),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF171A22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171A22),
    surfaceVariant = Color(0xFFEEF1F7),
    onSurfaceVariant = Color(0xFF596273),
    outline = Color(0xFFB5BECE),
    outlineVariant = Color(0xFFDFE3EB),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

val LocalVaultColors = staticCompositionLocalOf { DarkExtendedColors }

object VaultTheme {
    val colors: VaultExtendedColors
        @Composable get() = LocalVaultColors.current
}

@Composable
fun VaultGalleryTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) VaultDarkColorScheme else VaultLightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalVaultColors provides extended,
        LocalContentColor provides colorScheme.onBackground,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
