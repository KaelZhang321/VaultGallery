package com.vaultgallery.app.security

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.vaultgallery.app.R

enum class AppDisguisePreset(
    val aliasClassName: String,
    val displayName: String,
    val iconRes: Int,
) {
    DEFAULT(
        aliasClassName = "com.vaultgallery.app.LauncherDefault",
        displayName = "VaultGallery",
        iconRes = R.drawable.ic_vault_launcher,
    ),
    CALCULATOR(
        aliasClassName = "com.vaultgallery.app.LauncherCalculator",
        displayName = "计算器",
        iconRes = R.drawable.ic_disguise_calculator,
    ),
    NOTES(
        aliasClassName = "com.vaultgallery.app.LauncherNotes",
        displayName = "备忘录",
        iconRes = R.drawable.ic_disguise_notes,
    ),
    UTILITY(
        aliasClassName = "com.vaultgallery.app.LauncherUtility",
        displayName = "系统工具",
        iconRes = R.drawable.ic_disguise_utility,
    ),
}

object AppIconDisguiseManager {

    fun getCurrentPreset(context: Context): AppDisguisePreset {
        val pm = context.packageManager
        for (preset in AppDisguisePreset.entries) {
            val cn = ComponentName(context.packageName, preset.aliasClassName)
            val state = pm.getComponentEnabledSetting(cn)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return preset
            }
        }
        return AppDisguisePreset.DEFAULT
    }

    /**
     * Switches the visible launcher icon & name using Android `activity-alias`.
     * Enables the new alias BEFORE disabling the old ones so the launcher entry is never lost.
     */
    fun applyPreset(context: Context, target: AppDisguisePreset) {
        val pm = context.packageManager
        val enableCn = ComponentName(context.packageName, target.aliasClassName)
        pm.setComponentEnabledSetting(
            enableCn,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )

        for (preset in AppDisguisePreset.entries) {
            if (preset == target) continue
            val disableCn = ComponentName(context.packageName, preset.aliasClassName)
            pm.setComponentEnabledSetting(
                disableCn,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
