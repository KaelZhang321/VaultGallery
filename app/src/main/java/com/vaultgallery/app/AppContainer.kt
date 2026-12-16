package com.vaultgallery.app

import android.content.Context
import coil.ImageLoader
import com.vaultgallery.app.ai.LocalVisualAiEngine
import com.vaultgallery.app.cloud.GoogleDriveAuthManager
import com.vaultgallery.app.cloud.GoogleDriveClient
import com.vaultgallery.app.cloud.VaultSyncManager
import com.vaultgallery.app.crypto.VaultKeyManager
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.data.SealHiddenRepository
import com.vaultgallery.app.data.VaultDatabase
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.data.VaultPreferences
import com.vaultgallery.app.download.VaultDownloadManager
import com.vaultgallery.app.media.EncryptedChunkCache
import com.vaultgallery.app.media.createVaultImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val session = VaultSession()
    val keyManager = VaultKeyManager(appContext, session)
    val database = VaultDatabase.build(appContext, "vault_gallery.db")
    val decoyDatabase = VaultDatabase.build(appContext, "vault_gallery_decoy.db")
    val preferences = VaultPreferences(appContext)
    val repository = VaultMediaRepository(
        context = appContext,
        realDb = database,
        decoyDb = decoyDatabase,
        keyManager = keyManager,
    )
    val sealRepository = SealHiddenRepository(appContext)

    val encryptedChunkCache = EncryptedChunkCache(
        cacheRootDir = File(keyManager.getVaultDir(), "remote_cache"),
    )

    val driveAuthManager = GoogleDriveAuthManager(appContext)
    val driveClient = GoogleDriveClient()
    val syncManager = VaultSyncManager(
        context = appContext,
        authManager = driveAuthManager,
        driveClient = driveClient,
        keyManager = keyManager,
        dao = database.vaultMediaDao(),
        folderDao = database.vaultFolderDao(),
        repository = repository,
        preferences = preferences,
    )

    val imageLoader: ImageLoader = createVaultImageLoader(appContext, session)

    val downloadManager = VaultDownloadManager(
        context = appContext,
        preferences = preferences,
        taskDao = database.downloadTaskDao(),
        sealRepository = sealRepository,
        mediaRepository = repository,
        session = session,
        syncManager = syncManager,
    )

    val localAiEngine = LocalVisualAiEngine(
        context = appContext,
        embeddingDao = database.mediaAiEmbeddingDao(),
        tagDao = database.mediaAiTagDao(),
    )

    fun lockVaultAndClearMemory() {
        session.lock()
        imageLoader.memoryCache?.clear()
        CoroutineScope(Dispatchers.IO).launch {
            localAiEngine.releaseNeuralSessions()
        }
    }
}
