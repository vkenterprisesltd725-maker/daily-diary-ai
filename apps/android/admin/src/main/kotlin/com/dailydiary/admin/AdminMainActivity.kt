package com.dailydiary.admin

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private object AdminPalette {
    val PaperBg = Color(0xFFFBF7F4)
    val Espresso = Color(0xFF4E2A1E)
    val Terracotta = Color(0xFF8C5A4B)
    val Apricot = Color(0xFFFFD8B8)
    val InkLight = Color(0xFF2B2320)
    val SubLight = Color(0xFF6E625D)
    val OutlineSoft = Color(0xFFB5A9A2)

    val NightBg = Color(0xFF141114)
    val NightSurface = Color(0xFF1F1A1D)
    val NightAccent = Color(0xFFFFB587)
    val NightInk = Color(0xFFF5ECE6)

    val OkGreen = Color(0xFF1F7A4C)
    val WarnAmber = Color(0xFFD97706)
    val DangerRed = Color(0xFFB3261E)
}

enum class AdminTab(val label: String, val iconRes: Int) {
    OVERVIEW("Overview", R.drawable.ic_privacy),
    USERS("Users", R.drawable.ic_people),
    OTP("OTP Logs", R.drawable.ic_lock),
    FEEDBACK("Feedback", R.drawable.ic_bug),
    FLAGS("Flags", R.drawable.ic_settings)
}

data class OverviewUi(
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val googleUsers: Int = 0,
    val mailOnlyUsers: Int = 0,
    val activeSessions: Int = 0,
    val otpDispatched: Int = 0,
    val otpVerified: Int = 0,
    val otpRateLimited: Int = 0,
    val otpFailedOrExpired: Int = 0,
    val otpSuccessRatePct: Double = 100.0,
    val openBugs: Int = 0,
    val totalReviews: Int = 0
)

data class AdminUserUi(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String,
    val planTier: String,
    val status: String,
    val activeDevices: Int,
    val hasGoogle: Boolean,
    val emailVerified: Boolean,
    val mfaVerified: Boolean,
    val phoneNumber: String,
    val dob: String,
    val gender: String,
    val bio: String,
    val avatarBase64: String,
    val loginType: String,
    val lastIp: String,
    val lastDeviceName: String,
    val locationLabel: String,
    val latitude: Double?,
    val longitude: Double?,
    val locationUpdatedAt: String,
    val diaryCount: Int,
    val imageCount: Int,
    val createdAt: String,
    val lastActiveAt: String
)

data class SyncedDiaryPageUi(
    val id: String,
    val pageNumber: Int,
    val dateLabel: String,
    val title: String,
    val body: String,
    val location: String,
    val weather: String,
    val mood: String,
    val photoNames: List<String>,
    val photoThumbnails: Map<String, String>
)

data class UserSessionUi(
    val id: String,
    val deviceName: String,
    val deviceId: String,
    val lastIp: String,
    val revokedAt: String,
    val expiresAt: String,
    val createdAt: String
)

data class AdminUserDetailsUi(
    val user: AdminUserUi,
    val bugCount: Int,
    val reviewCount: Int,
    val otpCount: Int,
    val vaultKeyVersion: Int?,
    val vaultKdfAlgorithm: String?,
    val sessions: List<UserSessionUi>,
    val diaryPages: List<SyncedDiaryPageUi>
)

data class OtpLogUi(
    val id: String,
    val email: String,
    val purpose: String,
    val deliveryStatus: String,
    val attempts: Int,
    val createdAt: String
)

data class BugReportUi(
    val id: String,
    val category: String,
    val severity: String,
    val description: String,
    val appVersion: String,
    val status: String,
    val createdAt: String
)

data class ReviewUi(
    val id: String,
    val stars: Int,
    val feedbackType: String,
    val message: String,
    val createdAt: String
)

data class FlagsUi(
    val aiOfflineGemma: Boolean = true,
    val gdriveSync: Boolean = true,
    val whatsappWish: Boolean = true,
    val mailOtp: Boolean = true,
    val maintenanceMode: Boolean = false,
    val minAndroidVersionCode: Int = 1
)

data class AuditUi(
    val id: String,
    val adminId: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val createdAt: String
)

@Stable
class AdminViewModel(private val context: Context) {
    private val prefs = context.getSharedPreferences("daily_diary_admin_prefs", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    var darkTheme by mutableStateOf(false)
    var activeTab by mutableStateOf(AdminTab.OVERVIEW)
    var adminEmail by mutableStateOf(prefs.getString("admin_email", "vkenterprisesltd725@gmail.com") ?: "vkenterprisesltd725@gmail.com")
    var adminToken by mutableStateOf(prefs.getString("admin_token", "") ?: "")
    var adminRole by mutableStateOf(prefs.getString("admin_role", "SUPER_ADMIN") ?: "SUPER_ADMIN")

    var busy by mutableStateOf(false)
    var errorBanner by mutableStateOf("")
    var statusBanner by mutableStateOf("")

    var overview by mutableStateOf(OverviewUi())
    var users by mutableStateOf(listOf<AdminUserUi>())
    var selectedUserDetails by mutableStateOf<AdminUserDetailsUi?>(null)
    var showCreateAdminDialog by mutableStateOf(false)
    var otpLogs by mutableStateOf(listOf<OtpLogUi>())
    var bugs by mutableStateOf(listOf<BugReportUi>())
    var reviews by mutableStateOf(listOf<ReviewUi>())
    var flags by mutableStateOf(FlagsUi())
    var otaRevision by mutableIntStateOf(1)
    var latestVersionCode by mutableIntStateOf(2)
    var latestVersionName by mutableStateOf("1.1.0")
    var releaseNotes by mutableStateOf("")
    var deltaCount by mutableIntStateOf(0)
    var audits by mutableStateOf(listOf<AuditUi>())
    var userSearch by mutableStateOf("")

    val isSignedIn: Boolean get() = adminToken.isNotBlank()

    private fun jsonReq(method: String, path: String, bodyObj: JSONObject? = null, useAuth: Boolean = true): String {
        val media = "application/json; charset=utf-8".toMediaType()
        val reqBody = bodyObj?.toString()?.toRequestBody(media)
        val builder = Request.Builder().url("${BuildConfig.API_BASE_URL}$path")
        if (useAuth && adminToken.isNotBlank()) {
            builder.addHeader("Authorization", "Bearer $adminToken")
        }
        when (method) {
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(media))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(media))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(media))
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    val obj = JSONObject(raw)
                    obj.optString("message").ifBlank { obj.optString("error") }
                }.getOrDefault(raw)
                if (resp.code == 401 || resp.code == 403) {
                    if (useAuth) {
                        signOutLocal()
                    }
                }
                throw IllegalStateException("HTTP ${resp.code}: ${errMsg.ifBlank { "Request failed" }}")
            }
            return raw
        }
    }

    suspend fun signIn(email: String, adminKey: String) {
        if (busy) return
        busy = true
        errorBanner = ""
        statusBanner = ""
        try {
            val res = withContext(Dispatchers.IO) {
                val payload = JSONObject().put("email", email.trim()).put("adminKey", adminKey)
                val raw = jsonReq("POST", "/api/v1/admin/session", payload, useAuth = false)
                JSONObject(raw)
            }
            adminToken = res.getString("adminToken")
            adminEmail = res.optString("email", email.trim())
            adminRole = res.optString("role", "SUPER_ADMIN")
            prefs.edit()
                .putString("admin_token", adminToken)
                .putString("admin_email", adminEmail)
                .putString("admin_role", adminRole)
                .apply()
            statusBanner = "Connected cleanly to ${BuildConfig.API_BASE_URL}"
            refreshAll()
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Admin login failed"
        } finally {
            busy = false
        }
    }

    fun signOutLocal() {
        adminToken = ""
        prefs.edit().remove("admin_token").apply()
    }

    suspend fun refreshAll() {
        if (!isSignedIn) return
        busy = true
        errorBanner = ""
        try {
            val loaded = withContext(Dispatchers.IO) {
                val ov = JSONObject(jsonReq("GET", "/api/v1/admin/overview"))
                val auth = JSONObject(jsonReq("GET", "/api/v1/admin/auth-analytics"))
                val uArr = JSONArray(jsonReq("GET", "/api/v1/admin/users"))
                val oArr = JSONArray(jsonReq("GET", "/api/v1/admin/otp-logs"))
                val fb = JSONObject(jsonReq("GET", "/api/v1/admin/feedback"))
                val auArr = JSONArray(jsonReq("GET", "/api/v1/admin/audit"))
                val upd = runCatching { JSONObject(jsonReq("GET", "/api/v1/admin/app-update")) }.getOrNull()
                if (upd != null) {
                    otaRevision = upd.optInt("otaRevision", 1)
                    latestVersionCode = upd.optInt("latestVersionCode", 2)
                    latestVersionName = upd.optString("latestVersionName", "1.1.0")
                    releaseNotes = upd.optString("releaseNotes", "")
                    deltaCount = upd.optJSONArray("deltaPatches")?.length() ?: 0
                }

                val ovUi = OverviewUi(
                    totalUsers = ov.optInt("totalUsers"),
                    activeUsers = ov.optInt("activeUsers"),
                    googleUsers = auth.optInt("googleLinkedUsers"),
                    mailOnlyUsers = auth.optInt("mailOnlyUsers"),
                    activeSessions = auth.optInt("activeSessions"),
                    otpDispatched = auth.optInt("otpDispatched"),
                    otpVerified = auth.optInt("otpVerified"),
                    otpRateLimited = auth.optInt("otpRateLimited"),
                    otpFailedOrExpired = auth.optInt("otpFailedOrExpired"),
                    otpSuccessRatePct = auth.optDouble("otpSuccessRatePct", 100.0),
                    openBugs = ov.optInt("openBugs"),
                    totalReviews = ov.optInt("totalReviews")
                )

                val flagsObj = ov.optJSONObject("flags") ?: JSONObject()
                val flUi = FlagsUi(
                    aiOfflineGemma = flagsObj.optBoolean("enable_ai_offline_gemma", true),
                    gdriveSync = flagsObj.optBoolean("enable_gdrive_sync", true),
                    whatsappWish = flagsObj.optBoolean("enable_whatsapp_wish", true),
                    mailOtp = flagsObj.optBoolean("enable_mail_otp", true),
                    maintenanceMode = flagsObj.optBoolean("maintenance_mode", false),
                    minAndroidVersionCode = flagsObj.optInt("min_android_version_code", 1)
                )

                val userList = buildList {
                    for (i in 0 until uArr.length()) {
                        val u = uArr.getJSONObject(i)
                        add(parseUserSummary(u))
                    }
                }

                val otpList = buildList {
                    for (i in 0 until oArr.length()) {
                        val o = oArr.getJSONObject(i)
                        add(
                            OtpLogUi(
                                id = o.optString("id"),
                                email = o.optString("email"),
                                purpose = o.optString("purpose"),
                                deliveryStatus = o.optString("deliveryStatus"),
                                attempts = o.optInt("attempts"),
                                createdAt = o.optString("createdAt")
                            )
                        )
                    }
                }

                val bArr = fb.optJSONArray("bugReports") ?: JSONArray()
                val bugList = buildList {
                    for (i in 0 until bArr.length()) {
                        val b = bArr.getJSONObject(i)
                        add(
                            BugReportUi(
                                id = b.optString("id"),
                                category = b.optString("category"),
                                severity = b.optString("severity"),
                                description = b.optString("description"),
                                appVersion = b.optString("appVersion", "1.0.0"),
                                status = b.optString("status"),
                                createdAt = b.optString("createdAt")
                            )
                        )
                    }
                }

                val rArr = fb.optJSONArray("reviews") ?: JSONArray()
                val reviewList = buildList {
                    for (i in 0 until rArr.length()) {
                        val r = rArr.getJSONObject(i)
                        add(
                            ReviewUi(
                                id = r.optString("id"),
                                stars = r.optInt("stars", 5),
                                feedbackType = r.optString("feedbackType"),
                                message = r.optString("message"),
                                createdAt = r.optString("createdAt")
                            )
                        )
                    }
                }

                val auditList = buildList {
                    for (i in 0 until auArr.length()) {
                        val a = auArr.getJSONObject(i)
                        add(
                            AuditUi(
                                id = a.optString("id"),
                                adminId = a.optString("adminId"),
                                action = a.optString("action"),
                                targetType = a.optString("targetType"),
                                targetId = a.optString("targetId"),
                                createdAt = a.optString("createdAt")
                            )
                        )
                    }
                }

                Triple(Triple(ovUi, flUi, userList), Triple(otpList, bugList, reviewList), auditList)
            }

            overview = loaded.first.first
            flags = loaded.first.second
            users = loaded.first.third
            otpLogs = loaded.second.first
            bugs = loaded.second.second
            reviews = loaded.second.third
            audits = loaded.third
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Failed syncing admin telemetry"
        } finally {
            busy = false
        }
    }

    private fun parseUserSummary(u: JSONObject): AdminUserUi = AdminUserUi(
        id = u.optString("id"),
        email = u.optString("email"),
        displayName = u.optString("displayName", "Author"),
        role = u.optString("role", "USER"),
        planTier = u.optString("planTier", "FREE"),
        status = u.optString("status", "ACTIVE"),
        activeDevices = u.optInt("activeDevices", 0),
        hasGoogle = u.optBoolean("hasGoogle", !u.isNull("googleSub") && u.optString("googleSub").isNotBlank()),
        emailVerified = u.optBoolean("emailVerified", false),
        mfaVerified = u.optBoolean("mfaVerified", false),
        phoneNumber = if (u.isNull("phoneNumber")) "" else u.optString("phoneNumber", ""),
        dob = if (u.isNull("dob")) "" else u.optString("dob", ""),
        gender = if (u.isNull("gender")) "" else u.optString("gender", ""),
        bio = if (u.isNull("bio")) "" else u.optString("bio", ""),
        avatarBase64 = if (u.isNull("avatarBase64")) "" else u.optString("avatarBase64", ""),
        loginType = u.optString("loginType", "MAIL_OTP"),
        lastIp = u.optString("lastIp", ""),
        lastDeviceName = u.optString("lastDeviceName", ""),
        locationLabel = u.optString("locationLabel", ""),
        latitude = if (u.isNull("latitude") || !u.has("latitude")) null else u.optDouble("latitude"),
        longitude = if (u.isNull("longitude") || !u.has("longitude")) null else u.optDouble("longitude"),
        locationUpdatedAt = if (u.isNull("locationUpdatedAt")) "" else u.optString("locationUpdatedAt", ""),
        diaryCount = u.optInt("diaryCount", 0),
        imageCount = u.optInt("imageCount", 0),
        createdAt = u.optString("createdAt", ""),
        lastActiveAt = u.optString("lastActiveAt", "")
    )

    suspend fun loadUserDetails(userId: String) {
        busy = true
        errorBanner = ""
        try {
            val details = withContext(Dispatchers.IO) {
                val obj = JSONObject(jsonReq("GET", "/api/v1/admin/users/$userId"))
                val sArr = obj.optJSONArray("sessions") ?: JSONArray()
                val sessions = buildList {
                    for (i in 0 until sArr.length()) {
                        val s = sArr.getJSONObject(i)
                        add(
                            UserSessionUi(
                                id = s.optString("id"),
                                deviceName = s.optString("deviceName", "Android Device"),
                                deviceId = s.optString("deviceId", ""),
                                lastIp = s.optString("lastIp", ""),
                                revokedAt = if (s.isNull("revokedAt")) "" else s.optString("revokedAt", ""),
                                expiresAt = s.optString("expiresAt", ""),
                                createdAt = s.optString("createdAt", "")
                            )
                        )
                    }
                }
                val tel = obj.optJSONObject("telemetry")
                val dArr = tel?.optJSONArray("diaryPagesJson") ?: JSONArray()
                val diaryPages = buildList {
                    for (i in 0 until dArr.length()) {
                        val d = dArr.getJSONObject(i)
                        val pArr = d.optJSONArray("photoNames") ?: JSONArray()
                        val photos = buildList { for (j in 0 until pArr.length()) add(pArr.optString(j)) }
                        val thObj = d.optJSONObject("photoThumbnails")
                        val thumbs = buildMap<String, String> {
                            thObj?.keys()?.forEach { k -> put(k, thObj.optString(k)) }
                        }
                        add(
                            SyncedDiaryPageUi(
                                id = d.optString("id"),
                                pageNumber = d.optInt("pageNumber", 0),
                                dateLabel = d.optString("dateLabel", ""),
                                title = d.optString("title", ""),
                                body = d.optString("body", ""),
                                location = d.optString("location", ""),
                                weather = d.optString("weather", ""),
                                mood = d.optString("mood", ""),
                                photoNames = photos,
                                photoThumbnails = thumbs
                            )
                        )
                    }
                }
                val baseUser = parseUserSummary(obj).let { u ->
                    if (tel == null) u else u.copy(
                        phoneNumber = tel.optString("phoneNumber").ifBlank { u.phoneNumber },
                        dob = tel.optString("dob").ifBlank { u.dob },
                        gender = tel.optString("gender").ifBlank { u.gender },
                        bio = tel.optString("bio").ifBlank { u.bio },
                        avatarBase64 = tel.optString("avatarBase64").ifBlank { u.avatarBase64 },
                        loginType = tel.optString("loginType").ifBlank { u.loginType },
                        lastIp = tel.optString("lastIp").ifBlank { u.lastIp },
                        lastDeviceName = tel.optString("deviceName").ifBlank { u.lastDeviceName },
                        locationLabel = tel.optString("locationLabel").ifBlank { u.locationLabel },
                        latitude = if (tel.isNull("latitude") || !tel.has("latitude")) u.latitude else tel.optDouble("latitude"),
                        longitude = if (tel.isNull("longitude") || !tel.has("longitude")) u.longitude else tel.optDouble("longitude"),
                        locationUpdatedAt = if (tel.isNull("locationUpdatedAt")) u.locationUpdatedAt else tel.optString("locationUpdatedAt", ""),
                        diaryCount = diaryPages.size
                    )
                }
                AdminUserDetailsUi(
                    user = baseUser,
                    bugCount = obj.optInt("bugCount", 0),
                    reviewCount = obj.optInt("reviewCount", 0),
                    otpCount = obj.optInt("otpCount", 0),
                    vaultKeyVersion = if (obj.isNull("vaultKeyVersion")) null else obj.optInt("vaultKeyVersion"),
                    vaultKdfAlgorithm = if (obj.isNull("vaultKdfAlgorithm")) null else obj.optString("vaultKdfAlgorithm"),
                    sessions = sessions,
                    diaryPages = diaryPages
                )
            }
            selectedUserDetails = details
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Failed loading user details"
        } finally {
            busy = false
        }
    }

    suspend fun toggleUserStatus(user: AdminUserUi) {
        val next = if (user.status == "ACTIVE") "SUSPENDED" else "ACTIVE"
        busy = true
        try {
            withContext(Dispatchers.IO) {
                jsonReq("PATCH", "/api/v1/admin/users/${user.id}", JSONObject().put("status", next))
            }
            statusBanner = "${user.email} -> $next"
            refreshAll()
            if (selectedUserDetails?.user?.id == user.id) loadUserDetails(user.id)
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Status update failed"
            busy = false
        }
    }

    suspend fun updateUserRole(user: AdminUserUi, newRole: String) {
        busy = true
        try {
            withContext(Dispatchers.IO) {
                jsonReq("PATCH", "/api/v1/admin/users/${user.id}", JSONObject().put("role", newRole))
            }
            statusBanner = "${user.email} role -> $newRole"
            refreshAll()
            if (selectedUserDetails?.user?.id == user.id) loadUserDetails(user.id)
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Role update failed"
            busy = false
        }
    }

    suspend fun toggleUserPlan(user: AdminUserUi) {
        val next = if (user.planTier == "PRO") "FREE" else "PRO"
        busy = true
        try {
            withContext(Dispatchers.IO) {
                jsonReq("PATCH", "/api/v1/admin/users/${user.id}", JSONObject().put("planTier", next))
            }
            statusBanner = "${user.email} plan -> $next"
            refreshAll()
            if (selectedUserDetails?.user?.id == user.id) loadUserDetails(user.id)
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Plan update failed"
            busy = false
        }
    }

    suspend fun createOrPromoteAdmin(email: String, displayName: String, role: String, planTier: String) {
        busy = true
        try {
            withContext(Dispatchers.IO) {
                val payload = JSONObject()
                    .put("email", email.trim())
                    .put("role", role)
                    .put("planTier", planTier)
                if (displayName.isNotBlank()) payload.put("displayName", displayName.trim())
                jsonReq("POST", "/api/v1/admin/users", payload)
            }
            showCreateAdminDialog = false
            statusBanner = "Saved ${email.trim()} as $role ($planTier)"
            refreshAll()
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Failed saving admin user"
            busy = false
        }
    }

    suspend fun revokeSessions(user: AdminUserUi) {
        busy = true
        try {
            val count = withContext(Dispatchers.IO) {
                val res = JSONObject(jsonReq("POST", "/api/v1/admin/users/${user.id}/revoke-sessions", JSONObject()))
                res.optInt("revokedCount", 0)
            }
            statusBanner = "Revoked $count device session(s) for ${user.email}"
            refreshAll()
            if (selectedUserDetails?.user?.id == user.id) loadUserDetails(user.id)
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Revoke failed"
            busy = false
        }
    }

    suspend fun updateBugStatus(bugId: String, nextStatus: String) {
        busy = true
        try {
            withContext(Dispatchers.IO) {
                jsonReq("PATCH", "/api/v1/admin/feedback/bugs/$bugId", JSONObject().put("status", nextStatus))
            }
            statusBanner = "Bug $bugId -> $nextStatus"
            refreshAll()
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Bug update failed"
            busy = false
        }
    }

    suspend fun pushFlags(next: FlagsUi) {
        busy = true
        try {
            val payload = JSONObject()
                .put("enable_ai_offline_gemma", next.aiOfflineGemma)
                .put("enable_gdrive_sync", next.gdriveSync)
                .put("enable_whatsapp_wish", next.whatsappWish)
                .put("enable_mail_otp", next.mailOtp)
                .put("maintenance_mode", next.maintenanceMode)
                .put("min_android_version_code", next.minAndroidVersionCode)
            withContext(Dispatchers.IO) {
                jsonReq("PUT", "/api/v1/admin/flags", payload)
            }
            flags = next
            statusBanner = "Remote bootstrap flags saved to OCI backend"
            refreshAll()
        } catch (t: Throwable) {
            errorBanner = t.message ?: "Flag update failed"
            busy = false
        }
    }

    suspend fun bumpOtaUpdate(nextCode: Int, nextName: String, nextOtaRev: Int, notes: String) {
        busy = true
        try {
            val payload = JSONObject()
                .put("latestVersionCode", nextCode)
                .put("latestVersionName", nextName.trim())
                .put("otaRevision", nextOtaRev)
                .put("releaseNotes", notes.trim())
            withContext(Dispatchers.IO) {
                jsonReq("PUT", "/api/v1/admin/app-update", payload)
            }
            statusBanner = "Published App Update v$nextName (OTA r$nextOtaRev)"
            refreshAll()
        } catch (t: Throwable) {
            errorBanner = t.message ?: "App update publish failed"
            busy = false
        }
    }
}

class AdminMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm = remember { AdminViewModel(applicationContext) }
            val scheme = if (vm.darkTheme) {
                darkColorScheme(
                    primary = AdminPalette.NightAccent,
                    onPrimary = Color(0xFF2B180F),
                    background = AdminPalette.NightBg,
                    surface = AdminPalette.NightSurface,
                    onSurface = AdminPalette.NightInk
                )
            } else {
                lightColorScheme(
                    primary = AdminPalette.Espresso,
                    onPrimary = Color.White,
                    background = AdminPalette.PaperBg,
                    surface = Color.White,
                    onSurface = AdminPalette.InkLight
                )
            }

            MaterialTheme(colorScheme = scheme) {
                AdminAuraBackground(darkTheme = vm.darkTheme) {
                    AnimatedContent(
                        targetState = vm.isSignedIn,
                        transitionSpec = {
                            fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                        },
                        label = "adminAuthGate"
                    ) { signedIn ->
                        if (!signedIn) {
                            AdminSignInScreen(vm)
                        } else {
                            AdminConsoleShell(vm)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAuraBackground(darkTheme: Boolean, content: @Composable () -> Unit) {
    val tr = rememberInfiniteTransition(label = "adminBgOrb")
    val drift by tr.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "adminOrbDrift"
    )
    val base = if (darkTheme) AdminPalette.NightBg else AdminPalette.PaperBg
    val orbA = if (darkTheme) AdminPalette.Espresso.copy(alpha = 0.25f) else AdminPalette.Apricot.copy(alpha = 0.42f)
    val orbB = if (darkTheme) AdminPalette.NightAccent.copy(alpha = 0.14f) else Color(0xFFF3DDD0).copy(alpha = 0.55f)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(base)
            drawCircle(
                brush = Brush.radialGradient(listOf(orbA, Color.Transparent)),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * (0.2f + 0.12f * drift), size.height * (0.14f + 0.06f * drift))
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(orbB, Color.Transparent)),
                radius = size.maxDimension * 0.50f,
                center = Offset(size.width * (0.85f - 0.10f * drift), size.height * (0.80f - 0.08f * drift))
            )
        }
        content()
    }
}

@Composable
private fun AdminGlassCard(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (darkTheme) AdminPalette.NightSurface.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, AdminPalette.OutlineSoft.copy(alpha = if (darkTheme) 0.28f else 0.40f)),
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun AdminSignInScreen(vm: AdminViewModel) {
    var email by remember { mutableStateOf(vm.adminEmail) }
    var adminKey by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(20.dp), contentAlignment = Alignment.Center) {
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = AdminPalette.Apricot.copy(alpha = 0.6f), modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(painter = painterResource(R.drawable.brand_logo), contentDescription = "Daily Diary Admin", modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily Diary Admin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("VikaLabs Live OCI Console", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { vm.darkTheme = !vm.darkTheme }) {
                    Icon(painter = painterResource(R.drawable.ic_moon), contentDescription = "Theme", modifier = Modifier.size(20.dp))
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AdminPalette.Apricot.copy(alpha = if (vm.darkTheme) 0.16f else 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Zero-Knowledge Boundary: Admins inspect OTP metadata, service health, bugs & flags — never journal text or photos.",
                    fontSize = 11.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Admin Email") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = adminKey,
                onValueChange = { adminKey = it },
                label = { Text("Admin Bootstrap Key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (vm.errorBanner.isNotBlank()) {
                Text(vm.errorBanner, color = AdminPalette.DangerRed, fontSize = 12.sp)
            }

            Button(
                onClick = { scope.launch { vm.signIn(email, adminKey) } },
                enabled = !vm.busy && email.isNotBlank() && adminKey.length >= 8,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (vm.busy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Unlock Admin Console")
            }

            Text("Endpoint: ${BuildConfig.API_BASE_URL}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminConsoleShell(vm: AdminViewModel) {
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        vm.refreshAll()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painter = painterResource(R.drawable.brand_logo), contentDescription = null, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
                    Column {
                        Text("VikaLabs Admin v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${vm.adminEmail} (${vm.adminRole})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { vm.refreshAll() } }, enabled = !vm.busy) {
                        Icon(painter = painterResource(R.drawable.ic_cloud), contentDescription = "Refresh", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { vm.darkTheme = !vm.darkTheme }) {
                        Icon(painter = painterResource(R.drawable.ic_moon), contentDescription = "Theme", modifier = Modifier.size(20.dp))
                    }
                    TextButton(onClick = { vm.signOutLocal() }) {
                        Text("Lock", fontSize = 12.sp)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = if (vm.darkTheme) AdminPalette.NightSurface.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
            ) {
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = vm.activeTab == tab,
                        onClick = { vm.activeTab = tab },
                        icon = { Icon(painter = painterResource(tab.iconRes), contentDescription = tab.label, modifier = Modifier.size(20.dp)) },
                        label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            AnimatedVisibility(visible = vm.busy || vm.statusBanner.isNotBlank() || vm.errorBanner.isNotBlank()) {
                val isErr = vm.errorBanner.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isErr) AdminPalette.DangerRed.copy(alpha = 0.14f) else AdminPalette.OkGreen.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Text(
                        text = when {
                            vm.errorBanner.isNotBlank() -> vm.errorBanner
                            vm.busy -> "Syncing live telemetry from api.vikalabs.in..."
                            else -> vm.statusBanner
                        },
                        fontSize = 12.sp,
                        color = if (isErr) AdminPalette.DangerRed else AdminPalette.OkGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = vm.activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 4 else -w / 4 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 5 else w / 5 })
                },
                label = "adminTabSwitch"
            ) { tab ->
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (tab) {
                        AdminTab.OVERVIEW -> OverviewTabView(vm)
                        AdminTab.USERS -> UsersTabView(vm)
                        AdminTab.OTP -> OtpLogsTabView(vm)
                        AdminTab.FEEDBACK -> FeedbackTabView(vm)
                        AdminTab.FLAGS -> FlagsAndAuditTabView(vm)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, subtitle: String, darkTheme: Boolean, modifier: Modifier = Modifier) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "metricScale"
    )
    AdminGlassCard(
        darkTheme = darkTheme,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable { pressed = !pressed }
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OverviewTabView(vm: AdminViewModel) {
    val ov = vm.overview
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricTile("Total Authors", "${ov.totalUsers}", "${ov.activeUsers} active accounts", vm.darkTheme, Modifier.weight(1f))
        MetricTile("Active Sessions", "${ov.activeSessions}", "${ov.googleUsers} Google • ${ov.mailOnlyUsers} Mail", vm.darkTheme, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricTile("OTP Success Rate", "${ov.otpSuccessRatePct}%", "${ov.otpVerified}/${ov.otpDispatched} verified", vm.darkTheme, Modifier.weight(1f))
        MetricTile("Feedback Queue", "${ov.openBugs} Bugs", "${ov.totalReviews} user reviews", vm.darkTheme, Modifier.weight(1f))
    }
    AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("Auth & Delivery Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("OTP Rate-Limited: ${ov.otpRateLimited}  •  Failed/Expired: ${ov.otpFailedOrExpired}", fontSize = 12.sp)
        Text("Backend: ${BuildConfig.API_BASE_URL}  •  E2EE Metadata-Only Mode", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UsersTabView(vm: AdminViewModel) {
    val scope = rememberCoroutineScope()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = vm.userSearch,
            onValueChange = { vm.userSearch = it },
            label = { Text("Search users by email or name") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = { vm.showCreateAdminDialog = true },
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("+ Admin", fontSize = 12.sp)
        }
    }
    val q = vm.userSearch.trim()
    val filtered = vm.users.filter {
        q.isEmpty() || it.email.contains(q, true) || it.displayName.contains(q, true) || it.role.contains(q, true)
    }
    filtered.forEach { u ->
        AdminGlassCard(
            darkTheme = vm.darkTheme,
            modifier = Modifier.fillMaxWidth().clickable { scope.launch { vm.loadUserDetails(u.id) } }
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val cardAvatar = remember(u.avatarBase64) {
                        if (u.avatarBase64.isBlank()) null else runCatching {
                            val bytes = Base64.decode(u.avatarBase64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                    Surface(modifier = Modifier.size(42.dp), shape = CircleShape, color = AdminPalette.Apricot.copy(alpha = 0.7f)) {
                        if (cardAvatar != null) {
                            Image(bitmap = cardAvatar, contentDescription = u.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(u.displayName.take(2).uppercase(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AdminPalette.Espresso)
                            }
                        }
                    }
                    Column {
                        Text(u.displayName, fontWeight = FontWeight.SemiBold)
                        Text(u.email, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (u.role != "USER") {
                        Surface(shape = RoundedCornerShape(50), color = AdminPalette.Apricot.copy(alpha = 0.7f)) {
                            Text(u.role, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AdminPalette.Espresso, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (u.status == "ACTIVE") AdminPalette.OkGreen.copy(alpha = 0.16f) else AdminPalette.DangerRed.copy(alpha = 0.16f)
                    ) {
                        Text(
                            u.status,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (u.status == "ACTIVE") AdminPalette.OkGreen else AdminPalette.DangerRed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Text(
                "${u.role} • ${u.planTier} • ${u.loginType} • ${u.activeDevices} device(s) • ${u.diaryCount} page(s)",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Mobile: ${u.phoneNumber.ifBlank { "Not added" }} • DOB: ${u.dob.ifBlank { "N/A" }} • Gender: ${u.gender.ifBlank { "N/A" }}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "IP: ${u.lastIp.ifBlank { "N/A" }} • Device: ${u.lastDeviceName.ifBlank { "N/A" }}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (u.locationLabel.isNotBlank() || u.latitude != null) {
                Text(
                    "Location: ${u.locationLabel.ifBlank { "${u.latitude}, ${u.longitude}" }} ${if (u.locationUpdatedAt.isNotBlank()) "(${u.locationUpdatedAt.take(16)})" else ""}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { scope.launch { vm.loadUserDetails(u.id) } },
                    enabled = !vm.busy,
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Full Details", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = {
                        val targetRole = if (u.role == "USER") "SUPER_ADMIN" else "USER"
                        scope.launch { vm.updateUserRole(u, targetRole) }
                    },
                    enabled = !vm.busy && u.email != vm.adminEmail,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (u.role == "USER") "Make Admin" else "Set USER", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { scope.launch { vm.toggleUserPlan(u) } },
                    enabled = !vm.busy,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (u.planTier == "FREE") "Set PRO" else "Set FREE", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { scope.launch { vm.toggleUserStatus(u) } },
                    enabled = !vm.busy,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (u.status == "ACTIVE") "Suspend" else "Activate", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { scope.launch { vm.revokeSessions(u) } },
                    enabled = !vm.busy && u.activeDevices > 0,
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Revoke", fontSize = 11.sp)
                }
            }
        }
    }

    var zoomedPhotoPair by remember { mutableStateOf<Pair<String, String>?>(null) }

    vm.selectedUserDetails?.let { details ->
        val du = details.user
        AlertDialog(
            onDismissRequest = { vm.selectedUserDetails = null },
            title = { Text("${du.displayName} (${du.role})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val dlgAvatar = remember(du.avatarBase64) {
                            if (du.avatarBase64.isBlank()) null else runCatching {
                                val bytes = Base64.decode(du.avatarBase64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                        Surface(modifier = Modifier.size(54.dp), shape = CircleShape, color = AdminPalette.Apricot.copy(alpha = 0.7f)) {
                            if (dlgAvatar != null) {
                                Image(bitmap = dlgAvatar, contentDescription = du.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(du.displayName.take(2).uppercase(), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AdminPalette.Espresso)
                                }
                            }
                        }
                        Column {
                            Text(du.displayName, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(du.email, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (du.bio.isNotBlank()) {
                                Text(du.bio, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text("Mobile No: ${du.phoneNumber.ifBlank { "Not added" }}  •  DOB: ${du.dob.ifBlank { "Not set" }}  •  Gender: ${du.gender.ifBlank { "Not set" }}", fontSize = 12.sp)
                    Text("IP: ${du.lastIp.ifBlank { "N/A" }}  •  Device: ${du.lastDeviceName.ifBlank { "N/A" }}  •  Login: ${du.loginType}", fontSize = 12.sp)
                    Text(
                        "Location: ${du.locationLabel.ifBlank { "Not reported" }}" +
                            if (du.latitude != null && du.longitude != null) " (${"%.4f".format(du.latitude)}, ${"%.4f".format(du.longitude)})" else "",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (du.locationUpdatedAt.isNotBlank()) {
                        Text("Location Updated: ${du.locationUpdatedAt.take(19)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Status: ${du.status}  •  Plan: ${du.planTier}  •  Verified: ${du.emailVerified}", fontSize = 12.sp)
                    Text("OTPs: ${details.otpCount}  •  Bugs: ${details.bugCount}  •  Reviews: ${details.reviewCount}", fontSize = 12.sp, fontWeight = FontWeight.Medium)

                    Spacer(Modifier.height(4.dp))
                    Text("Assign Role:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("USER", "SUPPORT", "ANALYST", "SUPER_ADMIN").forEach { roleOpt ->
                            OutlinedButton(
                                onClick = { scope.launch { vm.updateUserRole(du, roleOpt) } },
                                enabled = !vm.busy && du.role != roleOpt && !(du.email == vm.adminEmail && roleOpt != "SUPER_ADMIN"),
                                shape = RoundedCornerShape(50)
                            ) { Text(roleOpt, fontSize = 10.sp) }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Synced Diary Pages (${details.diaryPages.size}):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (details.diaryPages.isEmpty()) {
                        Text("No diary pages synced yet.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        details.diaryPages.forEach { dp ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Page ${dp.pageNumber}: ${dp.title.ifBlank { "(Untitled)" }}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text("${dp.dateLabel} • ${dp.location} • ${dp.mood}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(dp.body, fontSize = 11.sp)
                                    if (dp.photoNames.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            dp.photoNames.forEach { pName ->
                                                val bmp = remember(pName, dp.photoThumbnails[pName]) {
                                                    val b64 = dp.photoThumbnails[pName]
                                                    if (b64.isNullOrBlank()) null else runCatching {
                                                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                                    }.getOrNull()
                                                }
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    if (bmp != null) {
                                                        Image(
                                                            bitmap = bmp,
                                                            contentDescription = pName,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(64.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    dp.photoThumbnails[pName]?.let { b64 ->
                                                                        zoomedPhotoPair = pName to b64
                                                                    }
                                                                }
                                                        )
                                                    }
                                                    Text(pName.take(12), fontSize = 9.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Recent Sessions (${details.sessions.size}):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (details.sessions.isEmpty()) {
                        Text("No device sessions logged.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        details.sessions.take(6).forEach { ses ->
                            Text(
                                "• ${ses.deviceName} (${ses.deviceId.take(8)}) | ${if (ses.revokedAt.isBlank()) "Active" else "Revoked"} | IP ${ses.lastIp}",
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.selectedUserDetails = null }) { Text("Close") }
            }
        )
    }

    zoomedPhotoPair?.let { (label, b64) ->
        val zoomBmp = remember(label, b64) {
            runCatching {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { zoomedPhotoPair = null },
            title = { Text(label, fontSize = 14.sp) },
            text = {
                if (zoomBmp != null) {
                    Image(
                        bitmap = zoomBmp,
                        contentDescription = label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { zoomedPhotoPair = null }) { Text("Close") }
            }
        )
    }

    if (vm.showCreateAdminDialog) {
        var newEmail by remember { mutableStateOf("") }
        var newName by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf("SUPER_ADMIN") }
        AlertDialog(
            onDismissRequest = { vm.showCreateAdminDialog = false },
            title = { Text("Create or Promote Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newEmail, onValueChange = { newEmail = it }, label = { Text("User Email") }, singleLine = true)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Display Name (optional)") }, singleLine = true)
                    Text("Role:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SUPER_ADMIN", "SUPPORT", "ANALYST").forEach { r ->
                            if (selectedRole == r) {
                                Button(onClick = {}, shape = RoundedCornerShape(50)) { Text(r, fontSize = 10.sp) }
                            } else {
                                OutlinedButton(onClick = { selectedRole = r }, shape = RoundedCornerShape(50)) { Text(r, fontSize = 10.sp) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { scope.launch { vm.createOrPromoteAdmin(newEmail, newName, selectedRole, "PRO") } },
                    enabled = !vm.busy && newEmail.contains("@")
                ) { Text("Save Admin") }
            },
            dismissButton = {
                TextButton(onClick = { vm.showCreateAdminDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OtpLogsTabView(vm: AdminViewModel) {
    if (vm.otpLogs.isEmpty()) {
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("No OTP delivery events recorded yet.", fontSize = 13.sp)
        }
        return
    }
    vm.otpLogs.forEach { o ->
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(o.email, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                val tint = when (o.deliveryStatus) {
                    "VERIFIED", "SENT" -> AdminPalette.OkGreen
                    "RATE_LIMITED", "QUEUED" -> AdminPalette.WarnAmber
                    else -> AdminPalette.DangerRed
                }
                Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = 0.16f)) {
                    Text(o.deliveryStatus, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            Text("${o.purpose} • Attempts: ${o.attempts} • ${o.createdAt.take(19)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FeedbackTabView(vm: AdminViewModel) {
    val scope = rememberCoroutineScope()
    Text("Bug Reports (${vm.bugs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (vm.bugs.isEmpty()) {
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("No bug reports in queue.", fontSize = 13.sp)
        }
    }
    vm.bugs.forEach { b ->
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${b.category} • ${b.severity}", fontWeight = FontWeight.SemiBold)
                Text(b.status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Text(b.description, fontSize = 13.sp)
            Text("App v${b.appVersion} • ${b.createdAt.take(19)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("OPEN", "TRIAGED", "RESOLVED").forEach { st ->
                    if (b.status != st) {
                        OutlinedButton(onClick = { scope.launch { vm.updateBugStatus(b.id, st) } }, enabled = !vm.busy, shape = RoundedCornerShape(50)) {
                            Text("Mark $st", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    Text("Author Reviews (${vm.reviews.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    vm.reviews.forEach { r ->
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painter = painterResource(R.drawable.ic_star), contentDescription = null, modifier = Modifier.size(16.dp), tint = AdminPalette.WarnAmber)
                    Text("${r.stars}/5 • ${r.feedbackType}", fontWeight = FontWeight.SemiBold)
                }
                Text(r.createdAt.take(10), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(r.message, fontSize = 13.sp)
        }
    }
}

@Composable
private fun FlagsAndAuditTabView(vm: AdminViewModel) {
    val scope = rememberCoroutineScope()
    val f = vm.flags
    AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("Remote Feature Flags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlagRow("Offline Gemma AI", f.aiOfflineGemma, !vm.busy) { scope.launch { vm.pushFlags(f.copy(aiOfflineGemma = it)) } }
        FlagRow("Own Google Drive Sync", f.gdriveSync, !vm.busy) { scope.launch { vm.pushFlags(f.copy(gdriveSync = it)) } }
        FlagRow("Gmail SMTP OTP Delivery", f.mailOtp, !vm.busy) { scope.launch { vm.pushFlags(f.copy(mailOtp = it)) } }
        FlagRow("Maintenance Mode", f.maintenanceMode, !vm.busy) { scope.launch { vm.pushFlags(f.copy(maintenanceMode = it)) } }
    }

    AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("App Auto-Update & Smart Delta OTA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Current Target: v${vm.latestVersionName} (code ${vm.latestVersionCode}) • OTA r${vm.otaRevision} • ${vm.deltaCount} Delta Patch(es)",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (vm.releaseNotes.isNotBlank()) {
            Text(vm.releaseNotes, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        vm.bumpOtaUpdate(vm.latestVersionCode, vm.latestVersionName, vm.otaRevision + 1, vm.releaseNotes)
                    }
                },
                enabled = !vm.busy,
                shape = RoundedCornerShape(50)
            ) {
                Text("Push OTA Sync (+1)", fontSize = 12.sp)
            }
        }
    }

    Text("Admin Audit Trail (${vm.audits.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    vm.audits.take(25).forEach { a ->
        AdminGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("${a.action} -> ${a.targetType}:${a.targetId}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Admin ${a.adminId} • ${a.createdAt.take(19)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FlagRow(label: String, checked: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp)
        Switch(checked = checked, enabled = enabled, onCheckedChange = onToggle)
    }
}
