package com.dailydiary.app.data.network

import com.dailydiary.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight REST client talking to our OCI Backend API (/api/v1 endpoints).
 * Note: Never sends plaintext diary entries, photos, todos, or birthdays.
 */
class BackendApiClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    var accessToken: String? = null

    suspend fun requestMailOtp(email: String): Result<JSONObject> = post("/api/v1/auth/otp/request", JSONObject().put("email", email))

    suspend fun verifyMailOtp(email: String, otp: String, deviceId: String, deviceName: String): Result<JSONObject> =
        post(
            "/api/v1/auth/otp/verify",
            JSONObject()
                .put("email", email)
                .put("otp", otp)
                .put("deviceId", deviceId)
                .put("deviceName", deviceName)
        )

    suspend fun signInWithGoogle(idToken: String, deviceId: String, deviceName: String): Result<JSONObject> =
        post(
            "/api/v1/auth/google",
            JSONObject()
                .put("idToken", idToken)
                .put("deviceId", deviceId)
                .put("deviceName", deviceName)
        )

    suspend fun putVaultHeader(wrappedDek: String, kdfSalt: String): Result<JSONObject> =
        put(
            "/api/v1/vault/header",
            JSONObject()
                .put("wrappedDek", wrappedDek)
                .put("kdfSalt", kdfSalt)
                .put("kdfAlgorithm", "Argon2id")
                .put("keyVersion", 1)
        )

    suspend fun submitBugReport(category: String, severity: String, description: String): Result<JSONObject> =
        post(
            "/api/v1/feedback/bugs",
            JSONObject()
                .put("category", category)
                .put("severity", severity.uppercase())
                .put("description", description)
                .put("appVersion", BuildConfig.VERSION_NAME)
        )

    suspend fun submitReview(stars: Int, type: String, message: String): Result<JSONObject> =
        post(
            "/api/v1/feedback/reviews",
            JSONObject()
                .put("stars", stars)
                .put("feedbackType", if (type.equals("Suggestion", true)) "SUGGESTION" else "REVIEW")
                .put("message", message)
        )

    suspend fun syncUserTelemetry(payload: JSONObject): Result<JSONObject> =
        post("/api/v1/user/telemetry", payload)

    private suspend fun post(path: String, body: JSONObject): Result<JSONObject> = execute("POST", path, body)
    private suspend fun put(path: String, body: JSONObject): Result<JSONObject> = execute("PUT", path, body)

    private suspend fun execute(method: String, path: String, body: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBody = body.toString().toRequestBody(jsonType)
            val builder = Request.Builder()
                .url("$baseUrl$path")
                .method(method, reqBody)
            accessToken?.let { builder.addHeader("Authorization", "Bearer $it") }

            client.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty().ifBlank { "{}" }
                val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
                if (!res.isSuccessful) {
                    throw IllegalStateException(sanitizeUserError(res.code, json.optString("error"), json.optString("message")))
                }
                json
            }
        }
    }

    private fun sanitizeUserError(code: Int, errCode: String, serverMsg: String): String {
        return when {
            code >= 500 -> "Service is temporarily busy. Please try again in a moment."
            errCode == "RATE_LIMITED" || errCode == "OTP_LOCKED" -> serverMsg.ifBlank { "Too many attempts. Please wait a bit." }
            errCode == "OTP_INVALID" || errCode == "OTP_EXPIRED" -> "Invalid or expired verification code."
            errCode == "INVALID_GOOGLE_TOKEN" || errCode == "EMAIL_NOT_VERIFIED" -> "Could not verify your Google account."
            code == 401 -> "Please sign in again."
            code == 403 -> "Account access unavailable."
            else -> "Unable to complete request right now."
        }
    }
}
