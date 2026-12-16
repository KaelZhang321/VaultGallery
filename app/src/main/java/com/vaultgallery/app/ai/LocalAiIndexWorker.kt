package com.vaultgallery.app.ai

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vaultgallery.app.VaultGalleryApp
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.ui.UnifiedLibraryItem

/**
 * Constrained background WorkManager job that incrementally indexes unindexed vault videos
 * while the device is charging and unlocked in REAL vault mode (zero plaintext written to disk).
 */
class LocalAiIndexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? VaultGalleryApp ?: return Result.success()
        val container = app.container
        if (!container.session.isUnlocked.value || container.session.vaultMode.value != VaultMode.REAL) {
            return Result.success()
        }

        val settings = container.preferences.snapshot()
        val activeEntities = container.database.vaultMediaDao().getAllActive()
        val items = activeEntities.map { entity ->
            UnifiedLibraryItem(
                key = "vault:${entity.id}",
                title = entity.originalName,
                mediaType = entity.mediaType,
                sizeBytes = entity.sizeBytes,
                durationMs = entity.durationMs,
                timestamp = entity.importedAt,
                isFavorite = entity.isFavorite,
                isEncryptedVault = true,
                sourceLabel = if (entity.syncStatus == SyncStatus.CLOUD_ONLY) "云端流播" else "加密保险箱",
                lastPositionMs = entity.lastPositionMs,
                lastPlayedAt = entity.lastPlayedAt,
                vaultEntity = entity,
            )
        }

        container.localAiEngine.indexMediaLibrary(
            items = items,
            session = container.session,
            encryptedFileFor = { id -> container.repository.getEncryptedMediaFile(id) },
            customTags = settings.customAiTags,
            respectBatteryGuard = true,
            requireCharging = settings.aiIndexOnlyCharging,
            forceRebuildForUpgrade = false,
        )
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "vault_local_ai_background_index"

        fun enqueueIfAllowed(context: Context, requireCharging: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresCharging(requireCharging)
                .build()
            val req = OneTimeWorkRequestBuilder<LocalAiIndexWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, req)
        }
    }
}
