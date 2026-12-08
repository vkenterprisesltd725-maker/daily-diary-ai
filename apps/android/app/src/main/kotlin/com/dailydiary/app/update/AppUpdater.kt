package com.dailydiary.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.dailydiary.app.BuildConfig
import com.dailydiary.app.calendar.IndianFestivalCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class DeltaPatchInfo(
    val patchUrl: String,
    val patchSha256: String,
    val patchSizeBytes: Long,
    val targetApkSha256: String
)

data class AppUpdateManifest(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val releaseNotes: String,
    val fullApkUrl: String,
    val fullApkSha256: String,
    val fullApkSizeBytes: Long,
    val otaRevision: Int,
    val bannerMessage: String,
    val deltaPatch: DeltaPatchInfo?
)

sealed interface UpdateOutcome {
    data class UpToDate(val otaRevision: Int, val banner: String) : UpdateOutcome
    data class ReadyToInstall(
        val versionName: String,
        val apkFile: File,
        val usedDelta: Boolean,
        val downloadedBytes: Long,
        val fullApkBytes: Long,
        val notes: String
    ) : UpdateOutcome
}

object AppUpdater {
    private val MAGIC = "DDPATCH1".toByteArray(Charsets.US_ASCII)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    fun installedApkSha256(context: Context): String {
        return runCatching {
            val file = File(context.applicationInfo.sourceDir)
            sha256File(file)
        }.getOrDefault("")
    }

    suspend fun fetchAndSyncManifest(context: Context): Result<AppUpdateManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val baseSha = installedApkSha256(context)
            val url = "${BuildConfig.API_BASE_URL}/api/v1/app/update-manifest?versionCode=${BuildConfig.VERSION_CODE}&apkSha256=$baseSha"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Update service unavailable")
                val obj = JSONObject(res.body?.string().orEmpty())

                // Apply Zero-Redownload Live OTA Content immediately
                val extraFestivals = obj.optJSONArray("extraFestivals")
                if (extraFestivals != null) {
                    IndianFestivalCalendar.applyOtaFestivals(extraFestivals)
                    context.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
                        .edit()
                        .putString("ota_festivals_json", extraFestivals.toString())
                        .putInt("ota_revision", obj.optInt("otaRevision", 1))
                        .apply()
                }

                val dpObj = obj.optJSONObject("deltaPatch")
                val delta = if (dpObj != null && dpObj.optString("patchUrl").isNotBlank()) {
                    DeltaPatchInfo(
                        patchUrl = dpObj.getString("patchUrl"),
                        patchSha256 = dpObj.optString("patchSha256"),
                        patchSizeBytes = dpObj.optLong("patchSizeBytes", 0L),
                        targetApkSha256 = dpObj.optString("targetApkSha256")
                    )
                } else null

                AppUpdateManifest(
                    latestVersionCode = obj.optInt("latestVersionCode", BuildConfig.VERSION_CODE),
                    latestVersionName = obj.optString("latestVersionName", BuildConfig.VERSION_NAME),
                    releaseNotes = obj.optString("releaseNotes", ""),
                    fullApkUrl = obj.optString("fullApkUrl", ""),
                    fullApkSha256 = obj.optString("fullApkSha256", ""),
                    fullApkSizeBytes = obj.optLong("fullApkSizeBytes", 0L),
                    otaRevision = obj.optInt("otaRevision", 1),
                    bannerMessage = obj.optString("bannerMessage", ""),
                    deltaPatch = delta
                )
            }
        }
    }

    suspend fun downloadSmartUpdate(context: Context, manifest: AppUpdateManifest): Result<UpdateOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            if (manifest.latestVersionCode <= BuildConfig.VERSION_CODE) {
                return@runCatching UpdateOutcome.UpToDate(manifest.otaRevision, manifest.bannerMessage)
            }
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outApk = File(updatesDir, "daily-diary-v${manifest.latestVersionCode}.apk")

            // If exact verified target APK is already staged in cache, reuse it immediately
            if (outApk.exists() && manifest.fullApkSha256.isNotBlank() && sha256File(outApk).equals(manifest.fullApkSha256, true)) {
                return@runCatching UpdateOutcome.ReadyToInstall(
                    versionName = manifest.latestVersionName,
                    apkFile = outApk,
                    usedDelta = manifest.deltaPatch != null,
                    downloadedBytes = manifest.deltaPatch?.patchSizeBytes ?: outApk.length(),
                    fullApkBytes = outApk.length(),
                    notes = manifest.releaseNotes
                )
            }

            // Try Smart Binary Delta Patch first (no need to re-download ~35MB native libraries!)
            val delta = manifest.deltaPatch
            if (delta != null) {
                val baseApk = File(context.applicationInfo.sourceDir)
                val patchRes = runCatching {
                    val patchBytes = downloadBytes(delta.patchUrl)
                    if (delta.patchSha256.isNotBlank() && !sha256Bytes(patchBytes).equals(delta.patchSha256, true)) {
                        error("Patch checksum mismatch")
                    }
                    applyDeltaPatch(baseApk, patchBytes, outApk)
                    if (manifest.fullApkSha256.isNotBlank() && !sha256File(outApk).equals(manifest.fullApkSha256, true)) {
                        error("Reconstructed APK checksum mismatch")
                    }
                    UpdateOutcome.ReadyToInstall(
                        versionName = manifest.latestVersionName,
                        apkFile = outApk,
                        usedDelta = true,
                        downloadedBytes = patchBytes.size.toLong(),
                        fullApkBytes = outApk.length(),
                        notes = manifest.releaseNotes
                    )
                }
                if (patchRes.isSuccess) return@runCatching patchRes.getOrThrow()
            }

            // Clean fallback to full signed APK download if device base differs
            require(manifest.fullApkUrl.isNotBlank()) { "Update package URL unavailable" }
            downloadToFile(manifest.fullApkUrl, outApk)
            if (manifest.fullApkSha256.isNotBlank() && !sha256File(outApk).equals(manifest.fullApkSha256, true)) {
                outApk.delete()
                error("Downloaded update checksum mismatch")
            }
            UpdateOutcome.ReadyToInstall(
                versionName = manifest.latestVersionName,
                apkFile = outApk,
                usedDelta = false,
                downloadedBytes = outApk.length(),
                fullApkBytes = outApk.length(),
                notes = manifest.releaseNotes
            )
        }
    }

    fun launchPackageInstaller(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    fun loadCachedOtaFestivals(context: Context) {
        val raw = context.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
            .getString("ota_festivals_json", null) ?: return
        runCatching { IndianFestivalCalendar.applyOtaFestivals(JSONArray(raw)) }
    }

    private fun applyDeltaPatch(baseApk: File, patchBytes: ByteArray, outFile: File) {
        DataInputStream(BufferedInputStream(GZIPInputStream(ByteArrayInputStream(patchBytes)))).use { dis ->
            val magic = ByteArray(8)
            dis.readFully(magic)
            require(magic.contentEquals(MAGIC)) { "Invalid delta header" }
            val fromHash = ByteArray(32).also { dis.readFully(it) }
            val toHash = ByteArray(32).also { dis.readFully(it) }
            val actualBase = sha256RawFile(baseApk)
            require(actualBase.contentEquals(fromHash)) { "Installed APK hash mismatch" }

            RandomAccessFile(baseApk, "r").use { raf ->
                FileOutputStream(outFile).use { fos ->
                    val copyBuf = ByteArray(65536)
                    while (true) {
                        val op = dis.read()
                        if (op == -1) break
                        if (op == 0) {
                            val offset = dis.readInt().toLong() and 0xffffffffL
                            var remaining = dis.readInt()
                            raf.seek(offset)
                            while (remaining > 0) {
                                val readNow = raf.read(copyBuf, 0, minOf(remaining, copyBuf.size))
                                if (readNow <= 0) error("Unexpected EOF in base APK")
                                fos.write(copyBuf, 0, readNow)
                                remaining -= readNow
                            }
                        } else if (op == 1) {
                            var remaining = dis.readInt()
                            while (remaining > 0) {
                                val readNow = dis.read(copyBuf, 0, minOf(remaining, copyBuf.size))
                                if (readNow <= 0) error("Unexpected EOF in patch stream")
                                fos.write(copyBuf, 0, readNow)
                                remaining -= readNow
                            }
                        } else {
                            error("Unknown patch opcode $op")
                        }
                    }
                }
            }
            val actualOut = sha256RawFile(outFile)
            require(actualOut.contentEquals(toHash)) { "Output APK digest mismatch" }
        }
    }

    private fun downloadBytes(url: String): ByteArray {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Download failed")
            return res.body?.bytes() ?: error("Empty body")
        }
    }

    private fun downloadToFile(url: String, dest: File) {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Download failed")
            val body = res.body ?: error("Empty body")
            body.byteStream().use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun sha256RawFile(file: File): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(65536)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest()
    }

    private fun sha256File(file: File): String =
        sha256RawFile(file).joinToString("") { "%02X".format(it) }

    private fun sha256Bytes(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02X".format(it) }
}
