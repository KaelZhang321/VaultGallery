package com.vaultgallery.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.data.UnlockMethod
import com.vaultgallery.app.ui.theme.GlassCard
import com.vaultgallery.app.ui.theme.IndigoGlow
import com.vaultgallery.app.ui.theme.ObsidianBackdrop
import com.vaultgallery.app.ui.theme.SecuritySpecPill
import com.vaultgallery.app.ui.theme.VaultTheme

/**
 * Pure unlock method selection policy:
 * - If biometric is disabled, always fall back to password.
 * - Otherwise honor the last-used method; if never recorded yet, default to biometric.
 */
internal fun resolveInitialUnlockMethod(
    biometricEnabled: Boolean,
    lastUnlockMethod: UnlockMethod?,
): UnlockMethod {
    if (!biometricEnabled) return UnlockMethod.PASSWORD
    return lastUnlockMethod ?: UnlockMethod.BIOMETRIC
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockScreen(
    isBusy: Boolean,
    authError: String?,
    biometricEnabled: Boolean,
    lastUnlockMethod: UnlockMethod?,
    settingsLoaded: Boolean = true,
    forcePasswordTrigger: Int = 0,
    onUnlockWithPassword: (String) -> Unit,
    onTriggerBiometric: () -> Unit,
    onClearError: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var userManuallySwitched by remember { mutableStateOf(false) }
    var activeMethod by remember {
        mutableStateOf(resolveInitialUnlockMethod(biometricEnabled, lastUnlockMethod))
    }
    var hasAutoTriggeredBiometric by remember { mutableStateOf(false) }
    var showOtherMethodsSheet by remember { mutableStateOf(false) }

    // Sync with persisted preference before user explicitly switches on this screen
    LaunchedEffect(biometricEnabled, lastUnlockMethod) {
        if (!biometricEnabled) {
            activeMethod = UnlockMethod.PASSWORD
        } else if (!userManuallySwitched) {
            activeMethod = resolveInitialUnlockMethod(biometricEnabled, lastUnlockMethod)
        }
    }

    // Automatically switch to password mode if user taps "改用主密码" inside system BiometricPrompt
    LaunchedEffect(forcePasswordTrigger) {
        if (forcePasswordTrigger > 0) {
            userManuallySwitched = true
            activeMethod = UnlockMethod.PASSWORD
            onClearError()
        }
    }

    // Auto-launch BiometricPrompt once on entry only after persisted lastUnlockMethod has loaded
    LaunchedEffect(settingsLoaded, activeMethod, biometricEnabled) {
        if (settingsLoaded && activeMethod == UnlockMethod.BIOMETRIC && biometricEnabled && !hasAutoTriggeredBiometric) {
            hasAutoTriggeredBiometric = true
            onTriggerBiometric()
        }
    }

    val colors = VaultTheme.colors

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = colors.textPrimary,
    ) { innerPadding ->
        ObsidianBackdrop(modifier = Modifier.padding(innerPadding)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Radiant concentric shield emblem
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(colors.accent.copy(alpha = 0.25f), Color.Transparent)
                                ),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(colors.accent.copy(alpha = 0.22f), IndigoGlow.copy(alpha = 0.22f))
                                    ),
                                    CircleShape,
                                )
                                .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "保险箱已锁定",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SecuritySpecPill(text = "AES-256-GCM · ZERO-PLAINTEXT")

                    Spacer(modifier = Modifier.height(28.dp))

                    AnimatedContent(
                        targetState = activeMethod,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "lockMethodTransition",
                    ) { method ->
                        when (method) {
                            UnlockMethod.BIOMETRIC -> {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            colors.accent.copy(alpha = 0.20f),
                                                            IndigoGlow.copy(alpha = 0.20f),
                                                        )
                                                    )
                                                )
                                                .border(1.5.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
                                                .clickable(enabled = !isBusy) { onTriggerBiometric() },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Fingerprint,
                                                contentDescription = "指纹解锁",
                                                tint = colors.accent,
                                                modifier = Modifier.size(48.dp),
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Text(
                                            text = "轻触验证指纹 / 面容解锁",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "通过硬件 Keystore 密钥安全解封保险箱",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            textAlign = TextAlign.Center,
                                        )

                                        if (!authError.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = authError,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }

                            UnlockMethod.PASSWORD -> {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            onClearError()
                                        },
                                        label = { Text("输入密码解锁") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { if (!isBusy) onUnlockWithPassword(password) }
                                        ),
                                        trailingIcon = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                Icon(
                                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = null,
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    if (!authError.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = authError,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))

                                    Button(
                                        onClick = { onUnlockWithPassword(password) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp),
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        } else {
                                            Text("立即解锁", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (biometricEnabled) {
                        Spacer(modifier = Modifier.height(18.dp))
                        TextButton(
                            onClick = { showOtherMethodsSheet = true },
                            enabled = !isBusy,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "其他登录方式",
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOtherMethodsSheet && biometricEnabled) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOtherMethodsSheet = false },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "选择登录方式",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                Text(
                    text = "登录成功后将自动记住你最后一次使用的方式",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )

                Spacer(modifier = Modifier.height(4.dp))

                UnlockMethodOptionCard(
                    icon = Icons.Default.Fingerprint,
                    title = "指纹 / 面容解锁",
                    subtitle = "使用系统硬件生物识别一键快速解锁",
                    selected = activeMethod == UnlockMethod.BIOMETRIC,
                    onClick = {
                        userManuallySwitched = true
                        activeMethod = UnlockMethod.BIOMETRIC
                        showOtherMethodsSheet = false
                        onClearError()
                        onTriggerBiometric()
                    },
                )

                UnlockMethodOptionCard(
                    icon = Icons.Default.Key,
                    title = "密码解锁",
                    subtitle = "输入主密码或伪装空间密码解锁",
                    selected = activeMethod == UnlockMethod.PASSWORD,
                    onClick = {
                        userManuallySwitched = true
                        activeMethod = UnlockMethod.PASSWORD
                        showOtherMethodsSheet = false
                        onClearError()
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun UnlockMethodOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = VaultTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.accent.copy(alpha = 0.12f) else colors.cardInnerSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colors.accent.copy(alpha = 0.55f) else colors.cardBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = if (selected) colors.accent.copy(alpha = 0.22f) else colors.accent.copy(alpha = 0.10f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "当前方式",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
