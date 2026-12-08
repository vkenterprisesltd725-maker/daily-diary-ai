package com.dailydiary.app.data.telemetry

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dailydiary.app.data.network.BackendApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class LocationTelemetryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ok = syncNow(applicationContext)
        return if (ok) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_PERIODIC_NAME = "daily_diary_hourly_location_telemetry"
        private const val UNIQUE_IMMEDIATE_NAME = "daily_diary_immediate_telemetry"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<LocationTelemetryWorker>(1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun enqueueImmediate(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<LocationTelemetryWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        suspend fun syncNow(context: Context): Boolean {
            val prefs = context.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
            val token = prefs.getString("access_token", null)?.trim().orEmpty()
            if (token.isBlank()) return true

            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val deviceId = prefs.getString("device_id", null)?.takeIf { it.isNotBlank() }
                ?: androidId.ifBlank { "android-${Build.MODEL.filter { it.isLetterOrDigit() }}" }
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val phone = prefs.getString("phone", "")?.trim().orEmpty()
            val dob = prefs.getString("dob", "")?.trim().orEmpty()
            val gender = prefs.getString("gender", "")?.trim().orEmpty()
            val bio = prefs.getString("tagline", "")?.trim().orEmpty()
            val avatarBase64 = prefs.getString("avatar_base64", "")?.trim().orEmpty()
            val displayName = prefs.getString("display_name", "")?.trim().orEmpty()
            val loginType = prefs.getString("login_type", "MAIL_OTP")?.trim().orEmpty()

            val bestLoc = resolveBestLocation(context)
            val lat = bestLoc?.latitude
            val lon = bestLoc?.longitude
            val label = if (lat != null && lon != null) {
                reverseGeocodeLabel(context, lat, lon)
                    ?: "${"%.4f".format(Locale.US, lat)}, ${"%.4f".format(Locale.US, lon)}"
            } else {
                prefs.getString("last_location_label", "")?.trim().orEmpty()
            }

            if (lat != null && lon != null) {
                prefs.edit()
                    .putString("last_location_lat", lat.toString())
                    .putString("last_location_lon", lon.toString())
                    .putString("last_location_label", label)
                    .putLong("last_location_ts", System.currentTimeMillis())
                    .apply()
            }

            val rawPages = prefs.getString("diary_pages_json", "[]") ?: "[]"
            val pagesArr = runCatching { JSONArray(rawPages) }.getOrElse { JSONArray() }

            val payload = JSONObject()
                .put("deviceId", deviceId)
                .put("deviceName", deviceName)
                .put("phoneNumber", phone)
                .put("dob", dob)
                .put("gender", gender)
                .put("bio", bio)
                .put("displayName", displayName)
                .put("loginType", loginType)
                .put("diaryPages", pagesArr)

            if (avatarBase64.isNotBlank()) {
                payload.put("avatarBase64", avatarBase64)
            }

            if (lat != null && lon != null) {
                payload.put("latitude", lat)
                payload.put("longitude", lon)
            }
            if (label.isNotBlank()) {
                payload.put("locationLabel", label)
            }

            val api = BackendApiClient().apply { accessToken = token }
            return api.syncUserTelemetry(payload).isSuccess
        }

        @SuppressLint("MissingPermission")
        private fun resolveBestLocation(context: Context): Location? {
            val hasFine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasFine && !hasCoarse) return null

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                val loc = runCatching {
                    if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
                }.getOrNull() ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            }
            return best
        }

        @Suppress("DEPRECATION")
        private fun reverseGeocodeLabel(context: Context, lat: Double, lon: Double): String? {
            return runCatching {
                val geocoder = Geocoder(context, Locale.getDefault())
                val list = geocoder.getFromLocation(lat, lon, 1)
                val addr = list?.firstOrNull() ?: return@runCatching null
                listOfNotNull(
                    addr.subLocality?.takeIf { it.isNotBlank() },
                    addr.locality?.takeIf { it.isNotBlank() },
                    addr.adminArea?.takeIf { it.isNotBlank() },
                    addr.countryCode?.takeIf { it.isNotBlank() }
                ).distinct().joinToString(", ").ifBlank { null }
            }.getOrNull()
        }
    }
}
