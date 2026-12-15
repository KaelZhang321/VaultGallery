package com.vaultgallery.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Adaptive backdrop canvas with a subtle aurora radial tint in both Light and Dark themes.
 */
@Composable
fun ObsidianBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = VaultTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backdropBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.backdropGlowStart,
                        colors.backdropGlowMid,
                        Color.Transparent,
                    ),
                    center = Offset(380f, 120f),
                    radius = 950f,
                )
            ),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VaultTheme.colors
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.cardSurface,
        contentColor = colors.textPrimary,
        tonalElevation = if (colors.isDark) 0.dp else 1.dp,
        shadowElevation = if (colors.isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun SecuritySpecPill(
    text: String,
    accent: Color = VaultTheme.colors.accent,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        contentColor = accent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

data class DockDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * Floating translucent pill bottom navigation dock adapting cleanly to Light and Dark themes.
 */
@Composable
fun FloatingGlassDock(
    destinations: List<DockDestination>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    forceDarkSurface: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val effectiveDark = colors.isDark || forceDarkSurface
    val dockSurface = if (effectiveDark) Color(0xE0141821) else colors.dockSurface
    val dockBorder = if (effectiveDark) Color(0xFF293142) else colors.dockBorder
    val activeText = if (effectiveDark) Color(0xFFF5F7FB) else colors.textPrimary
    val inactiveText = if (effectiveDark) Color(0xFFA7AFBF) else colors.textSecondary
    val accentColor = if (effectiveDark) SkyAccent else colors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = dockSurface,
            contentColor = activeText,
            shadowElevation = if (effectiveDark) 8.dp else 10.dp,
            border = BorderStroke(1.dp, dockBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val pillBg = if (selected) {
                        Brush.horizontalGradient(
                            listOf(
                                accentColor.copy(alpha = if (effectiveDark) 0.26f else 0.16f),
                                IndigoGlow.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                            )
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillBg)
                            .then(
                                if (selected) Modifier.border(
                                    1.dp,
                                    accentColor.copy(alpha = 0.45f),
                                    RoundedCornerShape(22.dp),
                                ) else Modifier
                            )
                            .clickable { onNavigate(dest.route) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) accentColor else inactiveText,
                                modifier = Modifier.size(19.dp),
                            )
                            if (dest.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .background(accentColor, CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = dest.label,
                            color = if (selected) activeText else inactiveText,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
