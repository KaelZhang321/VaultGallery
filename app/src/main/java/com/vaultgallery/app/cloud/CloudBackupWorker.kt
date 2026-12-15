package com.vaultgallery.app.cloud

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vaultgallery.app.VaultGalleryApp

class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? VaultGalleryApp)?.container ?: return Result.failure()
        // Only run full manifest-encrypted sync while VMK is unlocked in memory
        if (!container.session.isUnlocked.value) {
            return Result.success()
        }
        val summary = container.syncManager.syncNow()
        return if (summary.errorMessage == null && summary.failedCount == 0) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
