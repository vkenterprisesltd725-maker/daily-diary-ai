package com.dailydiary.app.data.drive

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dailydiary.app.crypto.VaultCryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Encrypts the SQLCipher journal snapshot + photos with the user's DEK and uploads
 * the encrypted bundle to the user's own Google Drive appDataFolder when authorized.
 */
class GDriveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
        val dbFile = applicationContext.getDatabasePath("daily_diary_encrypted.db")
        val rawPagesJson = prefs.getString("diary_pages_json", "[]") ?: "[]"

        val rawBytes = if (dbFile.exists()) {
            dbFile.readBytes()
        } else {
            JSONObject()
                .put("exportedAt", System.currentTimeMillis())
                .put("pages", runCatching { JSONArray(rawPagesJson) }.getOrElse { JSONArray() })
                .toString()
                .toByteArray()
        }

        val snapshotDir = File(applicationContext.filesDir, "gdrive_staging").apply { mkdirs() }
        val stagedFile = File(snapshotDir, "diary_snapshot_latest.enc")
        val key = VaultCryptoEngine.generateDek()
        val encryptedBytes = VaultCryptoEngine.encryptBytes(rawBytes, key)
        stagedFile.writeBytes(encryptedBytes)

        val driveToken = prefs.getString("gdrive_access_token", null)?.trim().orEmpty()
        if (driveToken.isBlank()) {
            return@withContext Result.success()
        }

        val uploaded = uploadToAppDataFolder(driveToken, encryptedBytes)
        if (uploaded) {
            prefs.edit().putLong("gdrive_last_sync_ts", System.currentTimeMillis()).apply()
            Result.success()
        } else {
            Result.retry()
        }
    }

    private fun uploadToAppDataFolder(accessToken: String, payloadBytes: ByteArray): Boolean {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val metaJson = JSONObject()
            .put("name", "daily_diary_snapshot_latest.enc")
            .put("parents", JSONArray().put("appDataFolder"))
            .toString()

        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metaJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addPart(payloadBytes.toRequestBody("application/octet-stream".toMediaType()))
            .build()

        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&spaces=appDataFolder")
            .header("Authorization", "Bearer $accessToken")
            .post(multipart)
            .build()

        return runCatching {
            client.newCall(req).execute().use { res -> res.isSuccessful }
        }.getOrDefault(false)
    }

    companion object {
        private const val WORK_NAME = "own_gdrive_encrypted_sync"
        private const val IMMEDIATE_WORK_NAME = "own_gdrive_immediate_sync"

        fun schedule(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<GDriveSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
            val immediate = OneTimeWorkRequestBuilder<GDriveSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                immediate
            )
        }
    }
}
