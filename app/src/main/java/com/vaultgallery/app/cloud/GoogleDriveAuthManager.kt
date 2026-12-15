package com.vaultgallery.app.cloud

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed interface DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthResult
    data class Failed(val message: String) : DriveAuthResult
}

/**
 * Handles modern Android Google Play Services OAuth authorization for the hidden
 * Google Drive `appDataFolder` scope (`https://www.googleapis.com/auth/drive.appdata`).
 */
class GoogleDriveAuthManager(private val context: Context) {

    private val requestedScopes = listOf(Scope(DRIVE_APPDATA_SCOPE))

    suspend fun requestAuthorization(): DriveAuthResult {
        return try {
            val request = AuthorizationRequest.Builder()
                .setRequestedScopes(requestedScopes)
                .build()

            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .await()

            when {
                result.hasResolution() && result.pendingIntent != null -> {
                    DriveAuthResult.NeedsResolution(result.pendingIntent!!)
                }
                !result.accessToken.isNullOrBlank() -> {
                    DriveAuthResult.Authorized(result.accessToken!!)
                }
                else -> {
                    DriveAuthResult.Failed("未能获取 Google Drive 访问令牌，请确认已配置 OAuth Client ID 与 SHA-1")
                }
            }
        } catch (e: Exception) {
            DriveAuthResult.Failed(e.localizedMessage ?: "Google Drive 授权失败")
        }
    }

    fun parseAuthorizationIntent(data: Intent?): DriveAuthResult {
        if (data == null) {
            return DriveAuthResult.Failed("授权已取消")
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                DriveAuthResult.Authorized(token)
            } else {
                DriveAuthResult.Failed("授权完成但未返回访问令牌")
            }
        } catch (e: Exception) {
            DriveAuthResult.Failed(e.localizedMessage ?: "解析授权结果失败")
        }
    }

    /**
     * Attempts to obtain a fresh access token silently (for WorkManager / background sync).
     * Returns null if interactive consent is required.
     */
    suspend fun getAccessTokenSilently(): String? {
        return when (val result = requestAuthorization()) {
            is DriveAuthResult.Authorized -> result.accessToken
            else -> null
        }
    }

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}
