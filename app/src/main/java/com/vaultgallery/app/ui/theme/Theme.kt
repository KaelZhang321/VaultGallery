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

// Core brand tokens aligned with VaultGallery v2.1 UI/UX Design Spec Section 3.1
val SkyAccent = Color(0xFF8B7CFF)      // Primary brand cool violet-blue accent (Dark)
val IndigoGlow = Color(0xFF7565E8)     // Pressed / emphasis brand tint
val InfoCyan = Color(0xFF5AC8FA)       // Information / cloud streaming tint
val EmeraldSynced = Color(0xFF55C99A)  // Success / verified backup tint
val AmberWarning = Color(0xFFEAB15B)   // Pending / attention tint
val RoseDanger = Color(0xFFF06C78)     // Error / destructive tint
val GlassBorder = Color(0x2EFFFFFF)

@Immutable
data class VaultExtendedColors(
    val isDark: Boolean,
    val backdropBase: Color,
    val backdropElevated: Color,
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
    val textTertiary: Color,
    val accent: Color,
    val buttonPrimary: Color,
    val info: Color,
    val synced: Color,
    val warning: Color,
    val danger: Color,
) {
    val success: Color get() = synced
}

private val DarkExtendedColors = VaultExtendedColors(
    isDark = true,
    backdropBase = Color(0xFF0B0D12),
    backdropElevated = Color(0xFF121722),
    backdropGlowStart = Color(0xFF8B7CFF).copy(alpha = 0.13f),
    backdropGlowMid = Color(0xFF5AC8FA).copy(alpha = 0.045f),
    cardSurface = Color(0xFF171D29),
    cardInnerSurface = Color(0xFF202838),
    cardBorder = Color(0xFF2A3444),
    dockSurface = Color(0xE6171D29),
    dockBorder = Color(0xFF2A3444),
    selectionTopBarSurface = Color(0xFF202838),
    thumbnailPlaceholder = Color(0xFF202838),
    textPrimary = Color(0xFFF4F6FA),
    textSecondary = Color(0xFFA9B2C2),
    textTertiary = Color(0xFF7D8798),
    accent = Color(0xFF8B7CFF),
    buttonPrimary = Color(0xFF7565E8),
    info = Color(0xFF5AC8FA),
    synced = Color(0xFF55C99A),
    warning = Color(0xFFEAB15B),
    danger = Color(0xFFF06C78),
)

private val LightExtendedColors = VaultExtendedColors(
    isDark = false,
    backdropBase = Color(0xFFF5F6FA),
    backdropElevated = Color(0xFFECEFF5),
    backdropGlowStart = Color(0xFF5F51D8).copy(alpha = 0.08f),
    backdropGlowMid = Color(0xFF5AC8FA).copy(alpha = 0.04f),
    cardSurface = Color(0xFFFFFFFF),
    cardInnerSurface = Color(0xFFECEFF5),
    cardBorder = Color(0xFFDCE1EA),
    dockSurface = Color(0xF5FFFFFF),
    dockBorder = Color(0xFFDCE1EA),
    selectionTopBarSurface = Color(0xFFECE8FF),
    thumbnailPlaceholder = Color(0xFFE7EAF2),
    textPrimary = Color(0xFF171B25),
    textSecondary = Color(0xFF596477),
    textTertiary = Color(0xFF778194),
    accent = Color(0xFF5F51D8),
    buttonPrimary = Color(0xFF5F51D8),
    info = Color(0xFF0284C7),
    synced = Color(0xFF21885F),
    warning = Color(0xFF9B640D),
    danger = Color(0xFFB83245),
)

private val VaultDarkColorScheme = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = Color(0xFF0F0B29),
    primaryContainer = Color(0xFF2B2459),
    onPrimaryContainer = Color(0xFFE9E6FF),
    secondary = Color(0xFF5AC8FA),
    onSecondary = Color(0xFF031F2B),
    tertiary = Color(0xFF55C99A),
    background = Color(0xFF0B0D12),
    onBackground = Color(0xFFF4F6FA),
    surface = Color(0xFF171D29),
    onSurface = Color(0xFFF4F6FA),
    surfaceVariant = Color(0xFF202838),
    onSurfaceVariant = Color(0xFFA9B2C2),
    outline = Color(0xFF3A465C),
    outlineVariant = Color(0xFF2A3444),
    error = Color(0xFFF06C78),
    onError = Color(0xFF2E070A),
)

private val VaultLightColorScheme = lightColorScheme(
    primary = Color(0xFF5F51D8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE8FF),
    onPrimaryContainer = Color(0xFF23196B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF21885F),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF171B25),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171B25),
    surfaceVariant = Color(0xFFECEFF5),
    onSurfaceVariant = Color(0xFF596477),
    outline = Color(0xFFB5BECE),
    outlineVariant = Color(0xFFDCE1EA),
    error = Color(0xFFB83245),
    onError = Color.White,
)

private val OledPureBlackExtendedColors = DarkExtendedColors.copy(
    backdropBase = Color(0xFF000000),
    backdropElevated = Color(0xFF080A0F),
    backdropGlowStart = Color(0xFF8B7CFF).copy(alpha = 0.08f),
    backdropGlowMid = Color(0xFF5AC8FA).copy(alpha = 0.025f),
    cardSurface = Color(0xFF10131C),
    cardInnerSurface = Color(0xFF171C28),
    cardBorder = Color(0xFF222938),
    dockSurface = Color(0xED0D1018),
    dockBorder = Color(0xFF252D3D),
)

private val VaultOledDarkColorScheme = VaultDarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF10131C),
    surfaceVariant = Color(0xFF171C28),
)

val LocalVaultColors = staticCompositionLocalOf { DarkExtendedColors }

object VaultTheme {
    val colors: VaultExtendedColors
        @Composable get() = LocalVaultColors.current
}

@Composable
fun VaultGalleryTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    oledPureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        useDark && oledPureBlack -> VaultOledDarkColorScheme
        useDark -> VaultDarkColorScheme
        else -> VaultLightColorScheme
    }
    val extended = when {
        useDark && oledPureBlack -> OledPureBlackExtendedColors
        useDark -> DarkExtendedColors
        else -> LightExtendedColors
    }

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
