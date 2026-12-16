package com.vaultgallery.app

import android.content.Context
import coil.ImageLoader
import com.vaultgallery.app.ai.LocalVisualAiEngine
import com.vaultgallery.app.cloud.GoogleDriveAuthManager
import com.vaultgallery.app.cloud.GoogleDriveClient
import com.vaultgallery.app.cloud.VaultSyncManager
import com.vaultgallery.app.cloud.WebDavClient
import com.vaultgallery.app.cloud.WebDavSyncManager
import com.vaultgallery.app.crypto.VaultKeyManager
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.data.SealHiddenRepository
import com.vaultgallery.app.data.VaultDatabase
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.data.VaultPreferences
import com.vaultgallery.app.download.VaultDownloadManager
import com.vaultgallery.app.media.EncryptedChunkCache
import com.vaultgallery.app.media.createVaultImageLoader
import com.vaultgallery.app.transfer.LanTransferServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    // Core lightweight dependencies needed immediately on startup
    val session = VaultSession()
    val keyManager = VaultKeyManager(appContext, session)
    val preferences = VaultPreferences(appContext)
    val database: VaultDatabase by lazy { VaultDatabase.build(appContext, "vault_gallery.db") }

    // Lazily initialized subsystems to keep cold-start main-thread time minimal
    val decoyDatabase: VaultDatabase by lazy { VaultDatabase.build(appContext, "vault_gallery_decoy.db") }

    val repository: VaultMediaRepository by lazy {
        VaultMediaRepository(
            context = appContext,
            realDb = database,
            decoyDbProvider = { decoyDatabase },
            keyManager = keyManager,
        )
    }
    val sealRepository: SealHiddenRepository by lazy { SealHiddenRepository(appContext) }

    val encryptedChunkCache: EncryptedChunkCache by lazy {
        EncryptedChunkCache(
            cacheRootDir = File(keyManager.getVaultDir(), "remote_cache"),
        )
    }

    val driveAuthManager: GoogleDriveAuthManager by lazy { GoogleDriveAuthManager(appContext) }
    val driveClient: GoogleDriveClient by lazy { GoogleDriveClient() }
    val syncManager: VaultSyncManager by lazy {
        VaultSyncManager(
            context = appContext,
            authManager = driveAuthManager,
            driveClient = driveClient,
            keyManager = keyManager,
            dao = database.vaultMediaDao(),
            folderDao = database.vaultFolderDao(),
            repository = repository,
            preferences = preferences,
        )
    }

    private val imageLoaderLazy = lazy { createVaultImageLoader(appContext, session) }
    val imageLoader: ImageLoader by imageLoaderLazy

    val downloadManager: VaultDownloadManager by lazy {
        VaultDownloadManager(
            context = appContext,
            preferences = preferences,
            taskDao = database.downloadTaskDao(),
            sealRepository = sealRepository,
            mediaRepository = repository,
            session = session,
            syncManager = syncManager,
        )
    }

    private val localAiEngineLazy = lazy {
        LocalVisualAiEngine(
            context = appContext,
            embeddingDao = database.mediaAiEmbeddingDao(),
            tagDao = database.mediaAiTagDao(),
        )
    }
    val localAiEngine: LocalVisualAiEngine by localAiEngineLazy

    val webDavClient: WebDavClient by lazy { WebDavClient() }
    val webDavSyncManager: WebDavSyncManager by lazy {
        WebDavSyncManager(
            client = webDavClient,
            preferences = preferences,
            keyManager = keyManager,
            dao = database.vaultMediaDao(),
            repository = repository,
        )
    }

    private val lanTransferServerLazy = lazy {
        LanTransferServer(
            context = appContext,
            session = session,
            repository = repository,
            onEncryptedImportComplete = { syncManager.enqueueAutoBackupIfEnabled() },
        )
    }
    val lanTransferServer: LanTransferServer by lanTransferServerLazy

    fun lockVaultAndClearMemory() {
        session.lock()
        if (lanTransferServerLazy.isInitialized()) {
            lanTransferServer.stop()
        }
        if (imageLoaderLazy.isInitialized()) {
            imageLoader.memoryCache?.clear()
        }
        if (localAiEngineLazy.isInitialized()) {
            CoroutineScope(Dispatchers.IO).launch {
                localAiEngine.releaseNeuralSessions()
            }
        }
    }
}
