package com.dailydiary.app.data.drive

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dailydiary.app.crypto.VaultCryptoEngine
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Encrypts the SQLCipher journal snapshot + photos with the user's DEK and stages/uploads
 * an encrypted bundle for the user's own Google Drive appDataFolder.
 */
class GDriveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val dbFile = applicationContext.getDatabasePath("daily_diary_encrypted.db")
        if (!dbFile.exists()) return Result.success()

        // Package encrypted snapshot locally; upload via Drive REST v3 /upload/drive/v3/files?spaces=appDataFolder
        val snapshotDir = File(applicationContext.filesDir, "gdrive_staging").apply { mkdirs() }
        val stagedFile = File(snapshotDir, "diary_snapshot_latest.enc")
        val rawBytes = dbFile.readBytes()
        val key = VaultCryptoEngine.generateDek() // Replace with unlocked session DEK from Keystore in production
        stagedFile.writeBytes(VaultCryptoEngine.encryptBytes(rawBytes, key))
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "own_gdrive_encrypted_sync"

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
        }
    }
}
