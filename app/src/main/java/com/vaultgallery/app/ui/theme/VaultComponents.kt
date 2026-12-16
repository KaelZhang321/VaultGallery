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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

/**
 * Responsive NavigationRail for Medium/Expanded windows (tablets & unfolded foldables).
 */
@Composable
fun AdaptiveNavRail(
    destinations: List<DockDestination>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    NavigationRail(
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary,
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        destinations.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest.route) },
                icon = {
                    Box {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            modifier = Modifier.size(22.dp),
                        )
                        if (dest.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .background(colors.accent, CircleShape),
                            )
                        }
                    }
                },
                label = {
                    Text(
                        text = dest.label,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

/**
 * Accessible TopBar Task Center trigger button (48dp min touch target).
 * Never encodes failure or pending status by color alone: pairs icon + count/spinner.
 */
@Composable
fun TaskStatusButton(
    activeCount: Int,
    pendingCount: Int,
    failedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val labelDesc = when {
        failedCount > 0 -> "任务中心：$failedCount 项失败"
        activeCount > 0 -> "任务中心：$activeCount 项进行中"
        pendingCount > 0 -> "任务中心：$pendingCount 项待处理"
        else -> "打开任务中心"
    }
    val tint = when {
        failedCount > 0 -> colors.danger
        activeCount > 0 -> colors.accent
        pendingCount > 0 -> colors.warning
        else -> colors.textPrimary
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = labelDesc },
        contentAlignment = Alignment.Center,
    ) {
        when {
            failedCount > 0 -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .background(colors.danger.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .border(1.dp, colors.danger.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "$failedCount",
                        color = colors.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            activeCount > 0 -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = if (activeCount > 9) "9+" else "$activeCount",
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            pendingCount > 0 -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .background(colors.warning.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .border(1.dp, colors.warning.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "$pendingCount",
                        color = colors.warning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

enum class MediaStatusBadgeType(val label: String) {
    VAULT_ENCRYPTED("保险箱"),
    PENDING_ENCRYPT("待加密"),
    CLOUD_ONLY("仅云端"),
    CLOUD_VERIFIED("已验证"),
    CLOUD_UNVERIFIED("待校验"),
    SYNC_ERROR("异常"),
}

typealias MediaStatusKind = MediaStatusBadgeType

@Composable
fun MediaStatusChip(
    kind: MediaStatusBadgeType,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val (icon, tint) = when (kind) {
        MediaStatusBadgeType.VAULT_ENCRYPTED -> Icons.Default.Lock to colors.accent
        MediaStatusBadgeType.PENDING_ENCRYPT -> Icons.Default.HourglassTop to colors.warning
        MediaStatusBadgeType.CLOUD_ONLY -> Icons.Default.CloudQueue to colors.info
        MediaStatusBadgeType.CLOUD_VERIFIED -> Icons.Default.CloudDone to colors.synced
        MediaStatusBadgeType.CLOUD_UNVERIFIED -> Icons.Default.CloudQueue to colors.warning
        MediaStatusBadgeType.SYNC_ERROR -> Icons.Default.CloudOff to colors.danger
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = kind.label,
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

enum class NoticeSeverity { INFO, WARNING, ERROR }

@Composable
fun SecurityNoticeBanner(
    severity: NoticeSeverity,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val (icon, tint) = when (severity) {
        NoticeSeverity.INFO -> Icons.Default.Info to colors.info
        NoticeSeverity.WARNING -> Icons.Default.WarningAmber to colors.warning
        NoticeSeverity.ERROR -> Icons.Default.ErrorOutline to colors.danger
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.32f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                if (description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = tint, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SecurityNoticeBanner(
    text: String,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    SecurityNoticeBanner(
        severity = if (isWarning) NoticeSeverity.WARNING else NoticeSeverity.INFO,
        title = if (isWarning) "安全提示" else "说明",
        description = text,
        modifier = modifier,
    )
}

@Composable
fun DestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val parts = message.split("\n\n", limit = 2)
    DestructiveConfirmDialog(
        title = title,
        summaryLine = parts.firstOrNull().orEmpty(),
        impactDetails = parts.getOrNull(1).orEmpty(),
        confirmLabel = confirmLabel,
        isDestructive = isDestructive,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * Standardized confirmation dialog for destructive or privacy-impacting actions
 * (Delete, Plaintext Export, Release Local Space, Clear Cookies).
 */
@Composable
fun DestructiveConfirmDialog(
    title: String,
    summaryLine: String,
    impactDetails: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VaultTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isDestructive) Icons.Default.WarningAmber else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (isDestructive) colors.danger else colors.accent,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardInnerSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                Text(
                    text = impactDetails,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (isDestructive) colors.danger else colors.accent,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.textSecondary)
            }
        },
    )
}
