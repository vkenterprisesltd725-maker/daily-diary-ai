package com.dailydiary.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailydiary.ai.AIService
import com.dailydiary.ai.InMemoryAiPreferences
import com.dailydiary.ai.JournalSnippet
import com.dailydiary.ai.LocalGemmaService
import com.dailydiary.ai.RewriteStyle
import com.dailydiary.app.BuildConfig
import com.dailydiary.app.audio.CozySoundPlayer
import com.dailydiary.app.crypto.VaultCryptoEngine
import com.dailydiary.app.data.drive.GDriveSyncWorker
import com.dailydiary.app.data.network.BackendApiClient
import com.dailydiary.app.data.telemetry.LocationTelemetryWorker
import com.dailydiary.app.notifications.ReminderScheduler
import com.dailydiary.app.theme.JournalThemePreset
import com.dailydiary.app.update.AppUpdater
import com.dailydiary.app.update.UpdateOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

data class AudioNoteUi(
    val id: String,
    val fileName: String,
    val durationSeconds: Int,
    val createdAtLabel: String
)

data class DiaryPageUi(
    val id: String,
    val pageNumber: Int,
    val dateLabel: String,
    val weather: String,
    val mood: String,
    val location: String,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val peopleIds: List<String>,
    val photoNames: List<String>,
    val photoThumbnails: Map<String, String> = emptyMap(),
    val audioNotes: List<AudioNoteUi> = emptyList()
)

data class PersonUi(
    val id: String,
    val name: String,
    val relation: String,
    val notes: String
)

data class TodoUi(
    val id: String,
    val title: String,
    val priority: String,
    val due: String,
    val done: Boolean
)

data class WeeklyHabitUi(
    val id: String,
    val name: String,
    val marks: List<String>
)

data class BirthdayUi(
    val id: String,
    val name: String,
    val monthDay: String,
    val dateLabel: String,
    val note: String,
    val remind9Am: Boolean
)

data class EventUi(
    val id: String,
    val isoDate: String,
    val month: String,
    val day: String,
    val title: String,
    val time: String,
    val location: String,
    val remindEnabled: Boolean = true,
    val remindMinutesBefore: Int = 30
)

data class SecretVaultNoteUi(
    val id: String,
    val title: String,
    val category: String,
    val secretText: String,
    val createdAtLabel: String
)

data class SecretVaultImageUi(
    val id: String,
    val fileName: String,
    val caption: String,
    val imageBase64: String,
    val createdAtLabel: String
)

enum class AppGate { AUTH, PROFILE_SETUP, VAULT_SETUP, LOCKED, MAIN }
enum class AppLockType { NONE, PIN, PASSWORD }
enum class MainTab { DIARY, TODOS, EVENTS, PROFILE }
enum class DiarySubView { PAGES, WEEKLY_RECAP, PEOPLE }
enum class ProfileSubView { HOME, EDIT_PROFILE, SECRET_VAULT, APP_SETTINGS, PRIVACY_POLICY, BUG_REPORT, REVIEWS }

class JournalViewModel(
    appContext: Context
) : ViewModel() {

    private val appCtx = appContext.applicationContext
    private val prefs = appCtx.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
    private val aiPreferences = InMemoryAiPreferences(initialEnabled = prefs.getBoolean("ai_enabled", true))
    val aiService: AIService = LocalGemmaService(appContext, aiPreferences)
    val soundPlayer = CozySoundPlayer(viewModelScope)
    val apiClient = BackendApiClient()

    val deviceId: String = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        ?: "android-${Build.MODEL.filter { it.isLetterOrDigit() }}"
    val deviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    var lockType by mutableStateOf(parseLockType(prefs.getString("lock_type", "PIN")))
    var vaultPin by mutableStateOf(prefs.getString("vault_pin", "2580") ?: "2580")
    private var vaultPasswordHash by mutableStateOf(prefs.getString("vault_password_hash", "") ?: "")
    var isSignedIn by mutableStateOf(prefs.getBoolean("signed_in", false))

    var secretVaultUnlocked by mutableStateOf(false)
    var secretNotes by mutableStateOf<List<SecretVaultNoteUi>>(emptyList())
    var secretImages by mutableStateOf<List<SecretVaultImageUi>>(emptyList())

    var gate by mutableStateOf(
        when {
            !prefs.getBoolean("signed_in", false) -> AppGate.AUTH
            !prefs.getBoolean("profile_onboarded", false) -> AppGate.PROFILE_SETUP
            !prefs.getBoolean("vault_ready", false) -> AppGate.VAULT_SETUP
            prefs.getString("lock_type", "PIN") == "NONE" -> AppGate.MAIN
            else -> AppGate.LOCKED
        }
    )
    var currentTab by mutableStateOf(MainTab.DIARY)
    var diarySubView by mutableStateOf(DiarySubView.PAGES)
    var profileSubView by mutableStateOf(ProfileSubView.HOME)

    var darkTheme by mutableStateOf(prefs.getBoolean("dark_theme", false))
    var lightPreset by mutableStateOf(JournalThemePreset.LIQUID_GLASS)
    var soundsEnabled by mutableStateOf(prefs.getBoolean("sounds_enabled", true)).also {
        soundPlayer.enabled = it.value
    }
    var autoKeyboardEnabled by mutableStateOf(prefs.getBoolean("auto_kb", true))
    var flagSecureEnabled by mutableStateOf(prefs.getBoolean("flag_secure", true))
    var biometricLockEnabled by mutableStateOf(true)
    var wifiOnlySync by mutableStateOf(true)
    var offlineAiEnabled by mutableStateOf(prefs.getBoolean("ai_enabled", true))

    var userEmail by mutableStateOf(prefs.getString("user_email", "") ?: "")
    var displayName by mutableStateOf(prefs.getString("display_name", "Journal Author") ?: "Journal Author")
    var tagline by mutableStateOf(prefs.getString("tagline", "Mindful journaling & daily intention") ?: "Mindful journaling & daily intention")
    var phone by mutableStateOf(prefs.getString("phone", "") ?: "")
    var dob by mutableStateOf(prefs.getString("dob", "") ?: "")
    var gender by mutableStateOf(prefs.getString("gender", "") ?: "")
    var avatarBase64 by mutableStateOf(prefs.getString("avatar_base64", "") ?: "")
    var loginType by mutableStateOf(prefs.getString("login_type", "MAIL_OTP") ?: "MAIL_OTP")
    var hasDriveAccess by mutableStateOf(!prefs.getString("gdrive_access_token", null).isNullOrBlank())
    val hasVaultReady: Boolean get() = prefs.getBoolean("vault_ready", false)
    var showDrivePromptDialog by mutableStateOf(false)

    var statusMessage by mutableStateOf<String?>(null)
    var authBusy by mutableStateOf(false)
    var authError by mutableStateOf<String?>(null)
    var hasGemmaWeights by mutableStateOf(aiService.hasGemmaWeights())
    var aiOutputPreview by mutableStateOf("")
    var aiResultText by mutableStateOf("")
    var aiTelemetryBadge by mutableStateOf("")
    var aiOutputIsRewrite by mutableStateOf(false)
    var aiBusy by mutableStateOf(false)
    var showAiBotSheet by mutableStateOf(false)
    var showLocationDialog by mutableStateOf(false)
    var showMigrationQrDialog by mutableStateOf(false)

    var otaRevision by mutableStateOf(prefs.getInt("ota_revision", 1))
    var updateBanner by mutableStateOf("")
    var updateStatusLabel by mutableStateOf("v${BuildConfig.VERSION_NAME} • Auto-Update Active")
    var updateCheckBusy by mutableStateOf(false)
    var readyUpdateOutcome by mutableStateOf<UpdateOutcome.ReadyToInstall?>(null)

    var currentPageIndex by mutableStateOf(0)
    var diarySearchOpen by mutableStateOf(false)
    var diarySearchQuery by mutableStateOf("")
    var personFilterId by mutableStateOf<String?>(null)

    var persons by mutableStateOf(
        listOf(
            PersonUi("p1", "Rohan Mehta", "Best Friend", "Co-brainstormed the app idea. Birthday Dec 06."),
            PersonUi("p2", "Ananya Sharma", "Sister", "Weekend walks & book club."),
            PersonUi("p3", "Dr. Verma", "Mentor", "Zero-knowledge security advisor."),
            PersonUi("p4", "The Morning Barista", "Character", "Recurring character at Hearthstone Cafe.")
        )
    )

    var entries by mutableStateOf(loadSavedEntries())

    var todos by mutableStateOf(
        listOf(
            TodoUi("t1", "Finalize manuscript draft for Chapter 4", "High", "Due Today, 5:00 PM", false),
            TodoUi("t2", "Review Cozy Paper Liquid Glass layout", "Med", "Today", false),
            TodoUi("t3", "Morning meditation & journaling session", "Low", "Done", true)
        )
    )

    var weeklyHabits by mutableStateOf(
        listOf(
            WeeklyHabitUi("w1", "Daily Diary Entry", listOf("✓", "✓", "✓", "✓", "✓", "✓", "·")),
            WeeklyHabitUi("w2", "Morning Workout", listOf("✓", "✓", "✗", "✓", "✓", "◐", "·")),
            WeeklyHabitUi("w3", "OCI & App Build", listOf("·", "✓", "✓", "✓", "◐", "✓", "·"))
        )
    )

    var events by mutableStateOf(loadSavedEvents())

    var birthdays by mutableStateOf(loadSavedBirthdays())

    init {
        apiClient.accessToken = prefs.getString("access_token", null)
        prefs.edit()
            .putString("device_id", deviceId)
            .putString("device_name", deviceName)
            .apply()
        persistEntries(entries)
        AppUpdater.loadCachedOtaFestivals(appCtx)
        autoSyncAndPrepareUpdates(manual = false)
        if (isSignedIn && apiClient.accessToken != null) {
            LocationTelemetryWorker.schedule(appCtx)
            syncTelemetryNow()
        }
    }

    private fun loadSavedEntries(): List<DiaryPageUi> {
        val raw = prefs.getString("diary_pages_json", null)
        if (!raw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
            if (arr != null && arr.length() > 0) {
                return buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val photosArr = o.optJSONArray("photoNames") ?: JSONArray()
                        val photoNames = buildList {
                            for (p in 0 until photosArr.length()) {
                                val s = photosArr.optString(p)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                        val thumbsObj = o.optJSONObject("photoThumbnails")
                        val thumbMap = mutableMapOf<String, String>()
                        if (thumbsObj != null) {
                            val keys = thumbsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = thumbsObj.optString(k)
                                if (v.isNotBlank()) thumbMap[k] = v
                            }
                        }
                        val peopleArr = o.optJSONArray("peopleIds") ?: JSONArray()
                        val peopleIds = buildList {
                            for (p in 0 until peopleArr.length()) {
                                val s = peopleArr.optString(p)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                        val audioArr = o.optJSONArray("audioNotes") ?: JSONArray()
                        val audioNotes = buildList {
                            for (a in 0 until audioArr.length()) {
                                val ao = audioArr.optJSONObject(a) ?: continue
                                val fName = ao.optString("fileName")
                                if (fName.isBlank()) continue
                                add(
                                    AudioNoteUi(
                                        id = ao.optString("id", "an_${a}"),
                                        fileName = fName,
                                        durationSeconds = ao.optInt("durationSeconds", 1),
                                        createdAtLabel = ao.optString("createdAtLabel", "Audio Note")
                                    )
                                )
                            }
                        }
                        add(
                            DiaryPageUi(
                                id = o.optString("id", "e$i"),
                                pageNumber = o.optInt("pageNumber", i + 1),
                                dateLabel = o.optString("dateLabel", "Today"),
                                weather = o.optString("weather", "24°C Clear"),
                                mood = o.optString("mood", "Calm"),
                                location = o.optString("location", "Home Desk"),
                                title = o.optString("title", "Journal Entry"),
                                body = o.optString("body", ""),
                                pinned = o.optBoolean("pinned", false),
                                peopleIds = peopleIds,
                                photoNames = photoNames,
                                photoThumbnails = thumbMap,
                                audioNotes = audioNotes
                            )
                        )
                    }
                }
            }
        }
        return listOf(
            DiaryPageUi(
                id = "e42",
                pageNumber = 42,
                dateLabel = "December 6th, 2026",
                weather = "24°C Clear",
                mood = "Calm",
                location = "Hearthstone Cafe, Mumbai",
                title = "Designing My Cozy AI Journal",
                body = "Today felt unusually calm at Hearthstone Cafe. Met Rohan Mehta to review the Cozy Paper Liquid Glass aesthetic.\n\n• Locked zero-knowledge Gmail encryption\n• Added weekly AI recap & offline Gemma 3 1B",
                pinned = true,
                peopleIds = listOf("p1", "p4"),
                photoNames = listOf("Morning_Espresso.enc", "Sketch_Notes.enc")
            ),
            DiaryPageUi(
                id = "e41",
                pageNumber = 41,
                dateLabel = "December 5th, 2026",
                weather = "21°C Light Rain",
                mood = "Focused",
                location = "Marine Drive, Mumbai",
                title = "OCI Server & Evening Walk",
                body = "Spoke with Dr. Verma about Oracle Cloud Always Free architecture for Mail OTP. Walked along Marine Drive with Ananya Sharma.",
                pinned = false,
                peopleIds = listOf("p2", "p3"),
                photoNames = listOf("Marine_Drive_Dusk.enc")
            )
        )
    }

    fun persistEntries(list: List<DiaryPageUi> = entries) {
        val arr = JSONArray()
        list.forEach { e ->
            val photosArr = JSONArray().apply { e.photoNames.forEach { put(it) } }
            val peopleArr = JSONArray().apply { e.peopleIds.forEach { put(it) } }
            val thumbsObj = JSONObject()
            e.photoThumbnails.forEach { (k, v) -> thumbsObj.put(k, v) }
            val audioArr = JSONArray()
            e.audioNotes.forEach { an ->
                audioArr.put(
                    JSONObject()
                        .put("id", an.id)
                        .put("fileName", an.fileName)
                        .put("durationSeconds", an.durationSeconds)
                        .put("createdAtLabel", an.createdAtLabel)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("pageNumber", e.pageNumber)
                    .put("dateLabel", e.dateLabel)
                    .put("weather", e.weather)
                    .put("mood", e.mood)
                    .put("location", e.location)
                    .put("title", e.title)
                    .put("body", e.body)
                    .put("pinned", e.pinned)
                    .put("peopleIds", peopleArr)
                    .put("photoNames", photosArr)
                    .put("photoThumbnails", thumbsObj)
                    .put("audioNotes", audioArr)
            )
        }
        prefs.edit().putString("diary_pages_json", arr.toString()).apply()
    }

    fun updateDiaryPage(pageId: String, transform: (DiaryPageUi) -> DiaryPageUi) {
        val next = entries.map { if (it.id == pageId) transform(it) else it }
        entries = next
        persistEntries(next)
    }

    fun prepareCameraCapture(
        context: Context,
        target: String,
        pageId: String = "",
        caption: String = ""
    ): Uri {
        val dir = File(context.filesDir, "camera_pending").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        prefs.edit()
            .putString("pending_cam_path", file.absolutePath)
            .putString("pending_cam_uri", uri.toString())
            .putString("pending_cam_target", target)
            .putString("pending_cam_page_id", pageId)
            .putString("pending_cam_caption", caption)
            .apply()
        return uri
    }

    fun completeCameraCapture(captured: Boolean) {
        val camPath = prefs.getString("pending_cam_path", "")?.trim().orEmpty()
        val camUriStr = prefs.getString("pending_cam_uri", "")?.trim().orEmpty()
        val target = prefs.getString("pending_cam_target", "")?.trim().orEmpty()
        val pageId = prefs.getString("pending_cam_page_id", "")?.trim().orEmpty()
        val caption = prefs.getString("pending_cam_caption", "")?.trim().orEmpty()
        prefs.edit()
            .remove("pending_cam_path")
            .remove("pending_cam_uri")
            .remove("pending_cam_target")
            .remove("pending_cam_page_id")
            .remove("pending_cam_caption")
            .apply()

        val file = if (camPath.isNotBlank()) File(camPath) else null
        val uri = if (camUriStr.isNotBlank()) runCatching { Uri.parse(camUriStr) }.getOrNull() else null
        val hasFile = file != null && file.exists() && file.length() > 0
        if (!captured && !hasFile) {
            runCatching { file?.delete() }
            statusMessage = "Camera capture cancelled"
            return
        }

        when (target) {
            "VAULT" -> {
                if (!secretVaultUnlocked) secretVaultUnlocked = true
                addSecretImageFromSource(file, uri, caption)
            }
            "AVATAR" -> {
                viewModelScope.launch {
                    val encoded = withContext(Dispatchers.IO) {
                        encodeCompressedSourceBase64(file, uri, maxSizePx = 360f, quality = 72)
                    }
                    runCatching { file?.delete() }
                    if (!encoded.isNullOrBlank()) {
                        avatarBase64 = encoded
                        prefs.edit().putString("avatar_base64", encoded).apply()
                        soundPlayer.playVaultUnlock()
                        statusMessage = "Profile picture updated from Camera"
                        syncTelemetryNow()
                    } else {
                        statusMessage = "Could not read camera photo"
                    }
                }
            }
            else -> {
                val resolvedPageId = pageId.ifBlank { entries.getOrNull(currentPageIndex)?.id.orEmpty() }
                if (resolvedPageId.isBlank()) {
                    runCatching { file?.delete() }
                    statusMessage = "Open a diary page to attach photo"
                    return
                }
                attachPhotoFromSource(resolvedPageId, file, uri, "Camera")
            }
        }
    }

    fun attachPhotoFromUri(pageId: String, uri: Uri, sourcePrefix: String) {
        attachPhotoFromSource(pageId, null, uri, sourcePrefix)
    }

    private fun attachPhotoFromSource(pageId: String, file: File?, uri: Uri?, sourcePrefix: String) {
        viewModelScope.launch {
            val encodedThumb = withContext(Dispatchers.IO) {
                encodeCompressedSourceBase64(file, uri, maxSizePx = 720f, quality = 72)
            }
            runCatching { file?.delete() }
            if (encodedThumb.isNullOrBlank()) {
                statusMessage = "Could not read captured image"
                return@launch
            }
            val rawName = file?.name?.takeLast(14)
                ?: uri?.lastPathSegment?.substringAfterLast('/')?.replace(Regex("[^A-Za-z0-9._-]"), "")?.takeLast(14).orEmpty()
            val photoTag = if (rawName.isNotBlank()) "${sourcePrefix}_${rawName}" else "${sourcePrefix}_${System.currentTimeMillis()}.jpg"
            updateDiaryPage(pageId) { page ->
                val nextNames = (page.photoNames + photoTag).distinct()
                val nextThumbs = page.photoThumbnails + (photoTag to encodedThumb)
                page.copy(photoNames = nextNames, photoThumbnails = nextThumbs)
            }
            soundPlayer.playVaultUnlock()
            statusMessage = "Encrypted & attached $photoTag"
            syncTelemetryNow()
        }
    }

    fun addAudioNoteToPage(pageId: String, audioFile: File, durationSeconds: Int) {
        if (!audioFile.exists() || audioFile.length() <= 0L) {
            statusMessage = "Audio recording was empty — hold slightly longer"
            return
        }
        soundPlayer.playVaultUnlock()
        val note = AudioNoteUi(
            id = "an_${System.currentTimeMillis()}",
            fileName = audioFile.name,
            durationSeconds = durationSeconds.coerceAtLeast(1),
            createdAtLabel = "Audio • ${durationSeconds.coerceAtLeast(1)}s"
        )
        updateDiaryPage(pageId) { page ->
            page.copy(audioNotes = page.audioNotes + note)
        }
        statusMessage = "Saved audio note (${durationSeconds.coerceAtLeast(1)}s)"
        syncTelemetryNow()
    }

    fun deleteAudioNote(pageId: String, noteId: String) {
        val target = entries.find { it.id == pageId }?.audioNotes?.find { it.id == noteId }
        if (target != null) {
            runCatching { File(File(appCtx.filesDir, "voice_notes"), target.fileName).delete() }
        }
        updateDiaryPage(pageId) { page ->
            page.copy(audioNotes = page.audioNotes.filterNot { it.id == noteId })
        }
        soundPlayer.playPaperClick()
        statusMessage = "Audio note removed"
        syncTelemetryNow()
    }

    fun updateProfileAvatar(uri: Uri) {
        viewModelScope.launch {
            val encoded = withContext(Dispatchers.IO) {
                encodeCompressedJpegBase64(appCtx, uri, maxSizePx = 360f, quality = 72)
            }
            if (!encoded.isNullOrBlank()) {
                avatarBase64 = encoded
                prefs.edit().putString("avatar_base64", encoded).apply()
                soundPlayer.playVaultUnlock()
                statusMessage = "Profile picture updated"
                syncTelemetryNow()
            } else {
                statusMessage = "Could not load selected profile picture"
            }
        }
    }

    private fun encodeCompressedJpegBase64(
        context: Context,
        uri: Uri,
        maxSizePx: Float = 720f,
        quality: Int = 68
    ): String? = encodeCompressedSourceBase64(null, uri, maxSizePx, quality)

    private fun encodeCompressedSourceBase64(
        file: File?,
        uri: Uri?,
        maxSizePx: Float = 720f,
        quality: Int = 72
    ): String? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file != null && file.exists() && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            } else if (uri != null) {
                appCtx.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOpts)
                }
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

            var sample = 1
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (maxDim / sample > 1280) sample *= 2

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = if (file != null && file.exists() && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            } else if (uri != null) {
                appCtx.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                }
            } else null
            if (bmp == null) return@runCatching null

            val exifOrient = runCatching {
                val exif = if (file != null && file.exists()) {
                    ExifInterface(file.absolutePath)
                } else if (uri != null) {
                    appCtx.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                } else null
                exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                    ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val rotDeg = when (exifOrient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rotDeg != 0f) {
                val mat = Matrix().apply { postRotate(rotDeg) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, mat, true)
                if (rotated !== bmp) bmp.recycle()
                bmp = rotated
            }

            val scale = minOf(1f, maxSizePx / maxOf(bmp.width, bmp.height).toFloat())
            val finalBmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bmp
            val baos = ByteArrayOutputStream()
            finalBmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            if (finalBmp !== bmp) bmp.recycle()
            finalBmp.recycle()
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun scheduleHourlyLocationTelemetry() {
        LocationTelemetryWorker.schedule(appCtx)
    }

    fun syncTelemetryNow() {
        if (apiClient.accessToken.isNullOrBlank()) return
        viewModelScope.launch {
            LocationTelemetryWorker.syncNow(appCtx)
        }
    }

    private fun loadSavedEvents(): List<EventUi> {
        val raw = prefs.getString("events_json", null)
        if (!raw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
            if (arr != null) {
                return buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val iso = o.optString("isoDate", "2026-12-08")
                        val d = runCatching { LocalDate.parse(iso) }.getOrDefault(LocalDate.of(2026, 12, 8))
                        add(
                            EventUi(
                                id = o.optString("id"),
                                isoDate = iso,
                                month = d.month.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(),
                                day = "%02d".format(d.dayOfMonth),
                                title = o.optString("title"),
                                time = o.optString("time"),
                                location = o.optString("location"),
                                remindEnabled = o.optBoolean("remindEnabled", true),
                                remindMinutesBefore = o.optInt("remindMinutesBefore", 30)
                            )
                        )
                    }
                }
            }
        }
        return listOf(
            EventUi("ev1", "2026-12-08", "DEC", "08", "Morning Reflection Retreat", "9:00 AM", "Community Garden", true, 30),
            EventUi("ev2", "2026-12-14", "DEC", "14", "Book Club: Slow Living", "7:00 PM", "Hearthstone Cafe", true, 30)
        )
    }

    private fun saveEvents(list: List<EventUi>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("isoDate", e.isoDate)
                    .put("title", e.title)
                    .put("time", e.time)
                    .put("location", e.location)
                    .put("remindEnabled", e.remindEnabled)
                    .put("remindMinutesBefore", e.remindMinutesBefore)
            )
        }
        prefs.edit().putString("events_json", arr.toString()).apply()
    }

    private fun loadSavedBirthdays(): List<BirthdayUi> {
        val raw = prefs.getString("birthdays_json", null)
        if (!raw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
            if (arr != null) {
                return buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            BirthdayUi(
                                id = o.optString("id"),
                                name = o.optString("name"),
                                monthDay = o.optString("monthDay"),
                                dateLabel = o.optString("dateLabel"),
                                note = o.optString("note"),
                                remind9Am = o.optBoolean("remind9Am", true)
                            )
                        )
                    }
                }
            }
        }
        return listOf(
            BirthdayUi("b1", "Rohan Mehta", "12-06", "Dec 06", "Best Friend", true),
            BirthdayUi("b2", "Priya Nair", "12-11", "Dec 11", "College Friend", true)
        )
    }

    private fun saveBirthdays(list: List<BirthdayUi>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("name", b.name)
                    .put("monthDay", b.monthDay)
                    .put("dateLabel", b.dateLabel)
                    .put("note", b.note)
                    .put("remind9Am", b.remind9Am)
            )
        }
        prefs.edit().putString("birthdays_json", arr.toString()).apply()
    }

    fun createEvent(title: String, isoDate: String, time: String, location: String, remindEnabled: Boolean, minutesBefore: Int = 30) {
        val date = runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull()
        if (title.isBlank() || date == null) {
            statusMessage = "Enter event title and YYYY-MM-DD date"
            return
        }
        val ev = EventUi(
            id = "ev${System.currentTimeMillis()}",
            isoDate = date.toString(),
            month = date.month.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(),
            day = "%02d".format(date.dayOfMonth),
            title = title.trim(),
            time = time.trim().ifBlank { "9:00 AM" },
            location = location.trim().ifBlank { "Personal" },
            remindEnabled = remindEnabled,
            remindMinutesBefore = minutesBefore
        )
        val next = (listOf(ev) + events).sortedBy { it.isoDate }
        events = next
        saveEvents(next)
        soundPlayer.playVaultUnlock()
        if (remindEnabled) {
            val scheduled = ReminderScheduler.scheduleEventReminder(appCtx, ev.id, ev.title, ev.isoDate, ev.time, ev.location, minutesBefore)
            statusMessage = if (scheduled) "Event added with reminder" else "Event saved to calendar"
        } else {
            statusMessage = "Event added to calendar"
        }
    }

    fun toggleEventReminder(id: String) {
        soundPlayer.playPaperClick()
        val next = events.map { ev ->
            if (ev.id != id) ev else {
                val updated = ev.copy(remindEnabled = !ev.remindEnabled)
                if (updated.remindEnabled) {
                    ReminderScheduler.scheduleEventReminder(appCtx, updated.id, updated.title, updated.isoDate, updated.time, updated.location, updated.remindMinutesBefore)
                } else {
                    ReminderScheduler.cancelReminder(appCtx, "ev-${updated.id}")
                }
                updated
            }
        }
        events = next
        saveEvents(next)
    }

    fun deleteEvent(id: String) {
        soundPlayer.playPaperClick()
        ReminderScheduler.cancelReminder(appCtx, "ev-$id")
        val next = events.filterNot { it.id == id }
        events = next
        saveEvents(next)
        statusMessage = "Event removed"
    }

    fun addBirthday(name: String, monthDayInput: String, note: String, remind9Am: Boolean) {
        val parts = monthDayInput.trim().split("-")
        val month = when (parts.size) {
            3 -> parts[1].toIntOrNull()
            2 -> parts[0].toIntOrNull()
            else -> null
        }
        val day = when (parts.size) {
            3 -> parts[2].toIntOrNull()
            2 -> parts[1].toIntOrNull()
            else -> null
        }
        val sampleDate = if (month != null && day != null) runCatching { LocalDate.of(2026, month, day) }.getOrNull() else null
        if (name.isBlank() || sampleDate == null) {
            statusMessage = "Enter name and date as MM-DD (e.g. 12-08)"
            return
        }
        val normMd = "%02d-%02d".format(sampleDate.monthValue, sampleDate.dayOfMonth)
        val label = "${sampleDate.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${"%02d".format(sampleDate.dayOfMonth)}"
        val b = BirthdayUi(
            id = "bd${System.currentTimeMillis()}",
            name = name.trim(),
            monthDay = normMd,
            dateLabel = label,
            note = note.trim(),
            remind9Am = remind9Am
        )
        val next = (listOf(b) + birthdays).sortedBy { it.monthDay }
        birthdays = next
        saveBirthdays(next)
        soundPlayer.playVaultUnlock()
        if (remind9Am) {
            ReminderScheduler.scheduleBirthdayReminder(appCtx, b.id, b.name, b.monthDay, b.note)
        }
        statusMessage = "Added ${b.name}'s birthday to calendar"
    }

    fun toggleBirthdayReminder(id: String) {
        soundPlayer.playPaperClick()
        val next = birthdays.map { b ->
            if (b.id != id) b else {
                val updated = b.copy(remind9Am = !b.remind9Am)
                if (updated.remind9Am) {
                    ReminderScheduler.scheduleBirthdayReminder(appCtx, updated.id, updated.name, updated.monthDay, updated.note)
                } else {
                    ReminderScheduler.cancelReminder(appCtx, "bd-${updated.id}")
                }
                updated
            }
        }
        birthdays = next
        saveBirthdays(next)
    }

    fun deleteBirthday(id: String) {
        soundPlayer.playPaperClick()
        ReminderScheduler.cancelReminder(appCtx, "bd-$id")
        val next = birthdays.filterNot { it.id == id }
        birthdays = next
        saveBirthdays(next)
        statusMessage = "Birthday removed"
    }

    fun autoSyncAndPrepareUpdates(manual: Boolean) {
        if (updateCheckBusy) return
        updateCheckBusy = true
        if (manual) updateStatusLabel = "Checking for OTA & delta updates..."
        viewModelScope.launch {
            val manifestRes = AppUpdater.fetchAndSyncManifest(appCtx)
            manifestRes.onSuccess { manifest ->
                otaRevision = manifest.otaRevision
                updateBanner = manifest.bannerMessage
                if (manifest.latestVersionCode > BuildConfig.VERSION_CODE) {
                    updateStatusLabel = if (manifest.deltaPatch != null) {
                        val patchMb = String.format(Locale.US, "%.1f MB", manifest.deltaPatch.patchSizeBytes / 1_048_576.0)
                        "Applying smart delta ($patchMb) -> v${manifest.latestVersionName}..."
                    } else {
                        "Preparing update v${manifest.latestVersionName}..."
                    }
                    val dlRes = AppUpdater.downloadSmartUpdate(appCtx, manifest)
                    dlRes.onSuccess { outcome ->
                        if (outcome is UpdateOutcome.ReadyToInstall) {
                            readyUpdateOutcome = outcome
                            val dlMb = String.format(Locale.US, "%.1f MB", outcome.downloadedBytes / 1_048_576.0)
                            val fullMb = String.format(Locale.US, "%.1f MB", outcome.fullApkBytes / 1_048_576.0)
                            updateStatusLabel = if (outcome.usedDelta) {
                                "Update v${outcome.versionName} Ready ($dlMb delta vs $fullMb full)"
                            } else {
                                "Update v${outcome.versionName} Ready ($dlMb)"
                            }
                            if (manual) statusMessage = updateStatusLabel
                        }
                    }.onFailure {
                        updateStatusLabel = "v${BuildConfig.VERSION_NAME} • OTA r${manifest.otaRevision}"
                        if (manual) statusMessage = "Could not fetch update package right now"
                    }
                } else {
                    readyUpdateOutcome = null
                    updateStatusLabel = "Up to date (v${BuildConfig.VERSION_NAME} • OTA r${manifest.otaRevision})"
                    if (manual) statusMessage = updateStatusLabel
                }
            }.onFailure {
                updateStatusLabel = "v${BuildConfig.VERSION_NAME} • Offline"
                if (manual) statusMessage = "Unable to reach update server right now"
            }
            updateCheckBusy = false
        }
    }

    fun checkUpdatesAndDownload() {
        autoSyncAndPrepareUpdates(manual = true)
    }

    fun installReadyUpdate() {
        val ready = readyUpdateOutcome ?: return
        soundPlayer.playVaultUnlock()
        AppUpdater.launchPackageInstaller(appCtx, ready.apkFile)
    }

    fun signInWithGoogleToken(idToken: String) {
        authBusy = true
        authError = null
        viewModelScope.launch {
            val res = apiClient.signInWithGoogle(idToken, deviceId, deviceName)
            authBusy = false
            res.onSuccess { json ->
                loginType = "GOOGLE"
                prefs.edit().putString("login_type", "GOOGLE").apply()
                val (isNewUser, requiresProfile) = applyAuthResponse(json)
                soundPlayer.playVaultUnlock()
                gate = nextGateAfterAuth(requiresProfileSetup = requiresProfile, isNewUser = isNewUser)
                statusMessage = if (requiresProfile) {
                    "Complete your profile once to get started ($userEmail)"
                } else {
                    "Welcome back, $displayName ($userEmail)"
                }
                scheduleHourlyLocationTelemetry()
                syncTelemetryNow()
            }.onFailure { err ->
                authError = "Google backend verification failed: ${err.message}"
                statusMessage = authError
            }
        }
    }

    fun requestMailOtp(email: String, onSent: () -> Unit) {
        if (!email.contains("@")) {
            authError = "Enter a valid email address"
            return
        }
        authBusy = true
        authError = null
        viewModelScope.launch {
            val res = apiClient.requestMailOtp(email.trim())
            authBusy = false
            res.onSuccess {
                soundPlayer.playPaperClick()
                statusMessage = "OTP dispatched to ${email.trim()}"
                onSent()
            }.onFailure { err ->
                authError = "OTP request error: ${err.message}"
            }
        }
    }

    fun verifyMailOtp(email: String, otp: String) {
        authBusy = true
        authError = null
        viewModelScope.launch {
            val res = apiClient.verifyMailOtp(email.trim(), otp.trim(), deviceId, deviceName)
            authBusy = false
            res.onSuccess { json ->
                loginType = "MAIL_OTP"
                prefs.edit().putString("login_type", "MAIL_OTP").apply()
                val (isNewUser, requiresProfile) = applyAuthResponse(json)
                soundPlayer.playVaultUnlock()
                gate = nextGateAfterAuth(requiresProfileSetup = requiresProfile, isNewUser = isNewUser)
                statusMessage = if (requiresProfile) {
                    "Complete your profile once to continue ($userEmail)"
                } else {
                    "Welcome back, $displayName ($userEmail)"
                }
                scheduleHourlyLocationTelemetry()
                syncTelemetryNow()
            }.onFailure { err ->
                authError = "OTP verification failed: ${err.message}"
            }
        }
    }

    fun continueLocalOfflineMode() {
        soundPlayer.playPaperClick()
        if (userEmail.isBlank()) userEmail = "local.author@dailydiary.app"
        loginType = "LOCAL"
        isSignedIn = false
        prefs.edit()
            .putBoolean("signed_in", false)
            .putString("login_type", "LOCAL")
            .putString("user_email", userEmail)
            .apply()
        gate = nextGateAfterAuth(
            requiresProfileSetup = !prefs.getBoolean("profile_onboarded", false),
            isNewUser = true
        )
    }

    private fun nextGateAfterAuth(
        requiresProfileSetup: Boolean = !prefs.getBoolean("profile_onboarded", false),
        isNewUser: Boolean = false
    ): AppGate {
        if (requiresProfileSetup) return AppGate.PROFILE_SETUP
        if (!isNewUser) {
            if (!prefs.getBoolean("vault_ready", false)) {
                lockType = AppLockType.NONE
                prefs.edit()
                    .putBoolean("vault_ready", true)
                    .putString("lock_type", AppLockType.NONE.name)
                    .apply()
            }
            return AppGate.MAIN
        }
        return if (!prefs.getBoolean("vault_ready", false)) AppGate.VAULT_SETUP else AppGate.MAIN
    }

    fun completeProfileOnboarding(
        name: String,
        bio: String,
        phoneNum: String,
        dobInput: String,
        genderInput: String
    ) {
        prefs.edit()
            .putBoolean("profile_onboarded", true)
            .putBoolean("profile_onboarded_${userEmail.trim().lowercase()}", true)
            .apply()
        saveProfile(name, bio, phoneNum, dobInput, genderInput)
        gate = if (prefs.getBoolean("vault_ready", false)) AppGate.MAIN else AppGate.VAULT_SETUP
        statusMessage = "Profile saved!"
    }

    fun openSignInPage() {
        soundPlayer.playPaperClick()
        authError = null
        gate = AppGate.AUTH
    }

    private fun applyAuthResponse(json: org.json.JSONObject): Pair<Boolean, Boolean> {
        val token = json.optString("accessToken", "")
        val userObj = json.optJSONObject("user")
        val email = userObj?.optString("email", userEmail) ?: userEmail
        val isNewUser = json.optBoolean("isNewUser", false)
        val name = userObj?.optString("displayName", "").orEmpty()
            .ifBlank { email.substringBefore("@").replaceFirstChar { it.uppercase() } }

        val serverPhone = userObj?.optString("phoneNumber", "").orEmpty()
        val serverDob = userObj?.optString("dob", "").orEmpty()
        val serverGender = userObj?.optString("gender", "").orEmpty()
        val serverBio = userObj?.optString("bio", "").orEmpty()
        val serverAvatar = userObj?.optString("avatarBase64", "").orEmpty()

        val switchedAccount = userEmail.isNotBlank() && !userEmail.equals(email, ignoreCase = true)
        apiClient.accessToken = token.ifBlank { null }
        userEmail = email
        displayName = name
        phone = if (serverPhone.isNotBlank()) serverPhone else if (isNewUser || switchedAccount) "" else phone
        dob = if (serverDob.isNotBlank()) serverDob else if (isNewUser || switchedAccount) "" else dob
        gender = if (serverGender.isNotBlank()) serverGender else if (isNewUser || switchedAccount) "" else gender
        if (serverBio.isNotBlank()) {
            tagline = serverBio
        } else if (isNewUser || switchedAccount) {
            tagline = "Mindful journaling & daily intention"
        }
        if (serverAvatar.isNotBlank()) {
            avatarBase64 = serverAvatar
        } else if (isNewUser || switchedAccount) {
            avatarBase64 = ""
        }

        val requiresProfileSetup = json.optBoolean(
            "requiresProfileSetup",
            isNewUser || phone.isBlank() || dob.isBlank() || gender.isBlank()
        )
        isSignedIn = true
        prefs.edit()
            .putBoolean("signed_in", true)
            .putBoolean("profile_onboarded", !requiresProfileSetup)
            .putBoolean("profile_onboarded_${email.trim().lowercase()}", !requiresProfileSetup)
            .putString("access_token", token)
            .putString("user_email", email)
            .putString("display_name", displayName)
            .putString("phone", phone)
            .putString("dob", dob)
            .putString("gender", gender)
            .putString("tagline", tagline)
            .putString("avatar_base64", avatarBase64)
            .apply()
        return isNewUser to requiresProfileSetup
    }

    fun signOut() {
        soundPlayer.playVaultLock()
        apiClient.accessToken = null
        isSignedIn = false
        prefs.edit().putBoolean("signed_in", false).remove("access_token").apply()
        gate = AppGate.AUTH
    }

    fun setAiToggle(enabled: Boolean) {
        soundPlayer.playPaperClick()
        offlineAiEnabled = enabled
        prefs.edit().putBoolean("ai_enabled", enabled).apply()
        viewModelScope.launch {
            aiService.setAiEnabled(enabled)
            statusMessage = if (enabled) "Offline Gemma 3 1B enabled" else "Offline AI turned off (0 MB model RAM)"
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        soundPlayer.playPaperClick()
        darkTheme = enabled
        prefs.edit().putBoolean("dark_theme", enabled).apply()
    }

    fun toggleSounds(enabled: Boolean) {
        soundsEnabled = enabled
        soundPlayer.enabled = enabled
        prefs.edit().putBoolean("sounds_enabled", enabled).apply()
        if (enabled) soundPlayer.playVaultUnlock()
    }

    fun toggleAutoKeyboard(enabled: Boolean) {
        soundPlayer.playPaperClick()
        autoKeyboardEnabled = enabled
        prefs.edit().putBoolean("auto_kb", enabled).apply()
    }

    fun toggleFlagSecure(enabled: Boolean) {
        soundPlayer.playPaperClick()
        flagSecureEnabled = enabled
        prefs.edit().putBoolean("flag_secure", enabled).apply()
    }

    fun saveProfile(
        name: String,
        bio: String,
        phoneNum: String,
        dobInput: String = dob,
        genderInput: String = gender
    ) {
        soundPlayer.playVaultUnlock()
        displayName = name.trim().ifBlank { displayName }
        tagline = bio.trim()
        phone = phoneNum.trim()
        dob = dobInput.trim()
        gender = genderInput.trim()
        prefs.edit()
            .putString("display_name", displayName)
            .putString("tagline", tagline)
            .putString("phone", phone)
            .putString("dob", dob)
            .putString("gender", gender)
            .apply()
        profileSubView = ProfileSubView.HOME
        statusMessage = "Profile updated"
        syncTelemetryNow()
    }

    fun setupVaultWithPassphrase(
        passphrase: String,
        customPin: String,
        initialLockType: AppLockType = AppLockType.PIN,
        customPassword: String = ""
    ) {
        val cleanPin = customPin.filter { it.isDigit() }.take(4).padEnd(4, '0')
        val effectiveType = when (initialLockType) {
            AppLockType.PASSWORD -> if (customPassword.length >= 4) AppLockType.PASSWORD else AppLockType.PIN
            else -> initialLockType
        }
        vaultPin = cleanPin
        lockType = effectiveType
        if (effectiveType == AppLockType.PASSWORD) {
            vaultPasswordHash = hashPasscode(customPassword)
            prefs.edit().putString("vault_password_hash", vaultPasswordHash).apply()
        }
        val dek = VaultCryptoEngine.generateDek()
        val salt = java.util.Base64.getEncoder().encodeToString(VaultCryptoEngine.generateDek().copyOf(16))
        val kekSecret = passphrase.ifBlank {
            if (effectiveType == AppLockType.PASSWORD) customPassword else cleanPin
        }
        val kek = VaultCryptoEngine.deriveKek(kekSecret, userEmail.ifBlank { "local@user" }, salt)
        val wrapped = VaultCryptoEngine.wrapDek(dek, kek)
        prefs.edit()
            .putBoolean("vault_ready", true)
            .putString("lock_type", effectiveType.name)
            .putString("vault_pin", cleanPin)
            .putString("wrapped_dek", wrapped)
            .apply()
        viewModelScope.launch {
            if (apiClient.accessToken != null) {
                apiClient.putVaultHeader(wrapped, salt)
            }
            soundPlayer.playVaultUnlock()
            gate = AppGate.MAIN
            statusMessage = when (effectiveType) {
                AppLockType.PIN -> "Vault protected with 4-Digit PIN & AES-256"
                AppLockType.PASSWORD -> "Vault protected with Password & AES-256"
                AppLockType.NONE -> "Vault ready (No App Passcode)"
            }
        }
    }

    private fun parseLockType(raw: String?): AppLockType = when (raw?.uppercase()) {
        "NONE" -> AppLockType.NONE
        "PASSWORD" -> AppLockType.PASSWORD
        else -> AppLockType.PIN
    }

    private fun hashPasscode(secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(secret.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPasscode(candidate: String): Boolean {
        return when (lockType) {
            AppLockType.NONE -> true
            AppLockType.PIN -> candidate == vaultPin
            AppLockType.PASSWORD -> vaultPasswordHash.isNotBlank() && hashPasscode(candidate) == vaultPasswordHash
        }
    }

    fun changeAppLock(currentInput: String, newType: AppLockType, newSecret: String): Boolean {
        if (lockType != AppLockType.NONE && !verifyPasscode(currentInput)) {
            statusMessage = "Current passcode does not match"
            return false
        }
        when (newType) {
            AppLockType.PIN -> {
                val digits = newSecret.filter { it.isDigit() }
                if (digits.length != 4) {
                    statusMessage = "Enter a valid 4-digit PIN"
                    return false
                }
                vaultPin = digits
                vaultPasswordHash = ""
                lockType = AppLockType.PIN
                prefs.edit()
                    .putString("lock_type", AppLockType.PIN.name)
                    .putString("vault_pin", digits)
                    .remove("vault_password_hash")
                    .apply()
                soundPlayer.playVaultUnlock()
                statusMessage = "Passcode updated to 4-Digit PIN"
                return true
            }
            AppLockType.PASSWORD -> {
                if (newSecret.length < 4) {
                    statusMessage = "Password must be at least 4 characters"
                    return false
                }
                vaultPasswordHash = hashPasscode(newSecret)
                lockType = AppLockType.PASSWORD
                prefs.edit()
                    .putString("lock_type", AppLockType.PASSWORD.name)
                    .putString("vault_password_hash", vaultPasswordHash)
                    .apply()
                soundPlayer.playVaultUnlock()
                statusMessage = "Passcode updated to Custom Password"
                return true
            }
            AppLockType.NONE -> return removeAppLock(currentInput)
        }
    }

    fun removeAppLock(currentInput: String): Boolean {
        if (lockType != AppLockType.NONE && !verifyPasscode(currentInput)) {
            statusMessage = "Current passcode does not match"
            return false
        }
        lockType = AppLockType.NONE
        vaultPasswordHash = ""
        prefs.edit()
            .putString("lock_type", AppLockType.NONE.name)
            .remove("vault_password_hash")
            .apply()
        soundPlayer.playVaultUnlock()
        statusMessage = "App passcode removed"
        return true
    }

    private fun getOrCreateLocalVaultDek(): ByteArray {
        val wrapped = prefs.getString("local_secret_vault_dek", null)
        val ksKey = runCatching { VaultCryptoEngine.getOrCreateKeystoreKey() }.getOrNull()
        if (!wrapped.isNullOrBlank() && ksKey != null) {
            runCatching {
                val raw = Base64.decode(wrapped, Base64.NO_WRAP)
                val iv = raw.copyOfRange(0, 12)
                val ct = raw.copyOfRange(12, raw.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(128, iv))
                return cipher.doFinal(ct)
            }
        }
        val dek = VaultCryptoEngine.generateDek()
        if (ksKey != null) {
            runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, ksKey)
                val combined = cipher.iv + cipher.doFinal(dek)
                prefs.edit().putString("local_secret_vault_dek", Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
            }
        }
        return dek
    }

    private fun secretVaultDir(): File = File(appCtx.filesDir, "secret_vault").apply { mkdirs() }

    fun unlockSecretVault(passcodeAttempt: String? = null): Boolean {
        if (lockType != AppLockType.NONE) {
            if (passcodeAttempt == null || !verifyPasscode(passcodeAttempt)) {
                soundPlayer.playVaultLock()
                statusMessage = "Wrong ${if (lockType == AppLockType.PIN) "PIN" else "password"} for Confidential Vault"
                return false
            }
        }
        soundPlayer.playVaultUnlock()
        secretVaultUnlocked = true
        viewModelScope.launch { loadDecryptedSecretVault() }
        return true
    }

    fun lockSecretVault() {
        secretVaultUnlocked = false
        secretNotes = emptyList()
        secretImages = emptyList()
    }

    private suspend fun loadDecryptedSecretVault() = withContext(Dispatchers.IO) {
        val dek = getOrCreateLocalVaultDek()
        val dir = secretVaultDir()

        val notesFile = File(dir, "vault_notes.enc")
        val loadedNotes = if (notesFile.exists()) {
            runCatching {
                val plain = VaultCryptoEngine.decryptBytes(notesFile.readBytes(), dek)
                val arr = JSONArray(String(plain, Charsets.UTF_8))
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            SecretVaultNoteUi(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                category = o.optString("category", "Confidential"),
                                secretText = o.optString("secretText"),
                                createdAtLabel = o.optString("createdAtLabel", "Saved locally")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        } else emptyList()

        val imgIdxFile = File(dir, "vault_images_index.enc")
        val loadedImgs = if (imgIdxFile.exists()) {
            runCatching {
                val plain = VaultCryptoEngine.decryptBytes(imgIdxFile.readBytes(), dek)
                val arr = JSONArray(String(plain, Charsets.UTF_8))
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val fName = o.optString("fileName")
                        val imgEncFile = File(dir, fName)
                        if (!imgEncFile.exists()) continue
                        val imgPlain = VaultCryptoEngine.decryptBytes(imgEncFile.readBytes(), dek)
                        val b64 = Base64.encodeToString(imgPlain, Base64.NO_WRAP)
                        add(
                            SecretVaultImageUi(
                                id = o.optString("id"),
                                fileName = fName,
                                caption = o.optString("caption", "Secret Image"),
                                imageBase64 = b64,
                                createdAtLabel = o.optString("createdAtLabel", "Saved locally")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        } else emptyList()

        withContext(Dispatchers.Main) {
            if (secretVaultUnlocked) {
                secretNotes = loadedNotes
                secretImages = loadedImgs
            }
        }
    }

    private suspend fun persistSecretNotes(list: List<SecretVaultNoteUi>) = withContext(Dispatchers.IO) {
        val dek = getOrCreateLocalVaultDek()
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("category", n.category)
                    .put("secretText", n.secretText)
                    .put("createdAtLabel", n.createdAtLabel)
            )
        }
        val enc = VaultCryptoEngine.encryptBytes(arr.toString().toByteArray(Charsets.UTF_8), dek)
        File(secretVaultDir(), "vault_notes.enc").writeBytes(enc)
    }

    private suspend fun persistSecretImagesIndex(list: List<SecretVaultImageUi>) = withContext(Dispatchers.IO) {
        val dek = getOrCreateLocalVaultDek()
        val arr = JSONArray()
        list.forEach { img ->
            arr.put(
                JSONObject()
                    .put("id", img.id)
                    .put("fileName", img.fileName)
                    .put("caption", img.caption)
                    .put("createdAtLabel", img.createdAtLabel)
            )
        }
        val enc = VaultCryptoEngine.encryptBytes(arr.toString().toByteArray(Charsets.UTF_8), dek)
        File(secretVaultDir(), "vault_images_index.enc").writeBytes(enc)
    }

    fun addSecretNote(title: String, category: String, secretText: String) {
        if (title.isBlank() && secretText.isBlank()) return
        val item = SecretVaultNoteUi(
            id = "sv_${System.currentTimeMillis()}",
            title = title.trim().ifBlank { category },
            category = category,
            secretText = secretText.trim(),
            createdAtLabel = "Local AES-256 • ${LocalDate.now()}"
        )
        val next = listOf(item) + secretNotes
        secretNotes = next
        soundPlayer.playVaultUnlock()
        statusMessage = "Confidential info encrypted & saved locally"
        viewModelScope.launch { persistSecretNotes(next) }
    }

    fun deleteSecretNote(id: String) {
        val next = secretNotes.filterNot { it.id == id }
        secretNotes = next
        soundPlayer.playPaperClick()
        statusMessage = "Confidential item deleted from device"
        viewModelScope.launch { persistSecretNotes(next) }
    }

    fun addSecretImageFromUri(uri: Uri, caption: String = "Private Photo") {
        addSecretImageFromSource(null, uri, caption)
    }

    private fun addSecretImageFromSource(file: File?, uri: Uri?, caption: String = "Private Photo") {
        viewModelScope.launch {
            val jpegB64 = withContext(Dispatchers.IO) {
                encodeCompressedSourceBase64(file, uri, maxSizePx = 1280f, quality = 82)
            }
            runCatching { file?.delete() }
            if (jpegB64.isNullOrBlank()) {
                statusMessage = "Could not import confidential image"
                return@launch
            }
            val id = "svimg_${System.currentTimeMillis()}"
            val fileName = "$id.enc"
            withContext(Dispatchers.IO) {
                val dek = getOrCreateLocalVaultDek()
                val rawJpeg = Base64.decode(jpegB64, Base64.NO_WRAP)
                val enc = VaultCryptoEngine.encryptBytes(rawJpeg, dek)
                File(secretVaultDir(), fileName).writeBytes(enc)
            }
            val item = SecretVaultImageUi(
                id = id,
                fileName = fileName,
                caption = caption.ifBlank { "Private Image" },
                imageBase64 = jpegB64,
                createdAtLabel = "Local AES-256 • ${LocalDate.now()}"
            )
            val next = listOf(item) + secretImages
            secretImages = next
            persistSecretImagesIndex(next)
            soundPlayer.playVaultUnlock()
            statusMessage = "Encrypted image saved in local Confidential Vault"
        }
    }

    fun deleteSecretImage(id: String) {
        val target = secretImages.find { it.id == id }
        val next = secretImages.filterNot { it.id == id }
        secretImages = next
        soundPlayer.playPaperClick()
        statusMessage = "Confidential image permanently deleted"
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (target != null) File(secretVaultDir(), target.fileName).delete()
            }
            persistSecretImagesIndex(next)
        }
    }

    fun runAiTask(taskKind: String, question: String = "") {
        if (!offlineAiEnabled) {
            aiResultText = ""
            aiTelemetryBadge = ""
            aiOutputIsRewrite = false
            aiOutputPreview = "Offline AI is switched OFF in App Settings."
            statusMessage = aiOutputPreview
            return
        }
        val snippets = entries.map { e ->
            JournalSnippet(
                id = e.id,
                dateLabel = e.dateLabel,
                title = e.title,
                body = e.body,
                mood = e.mood,
                location = e.location,
                people = e.peopleIds.mapNotNull { pid -> persons.find { it.id == pid }?.name }
            )
        }
        val cur = snippets.getOrNull(currentPageIndex)
        aiBusy = true
        aiOutputIsRewrite = taskKind in setOf("rewrite", "grammar", "bullets", "markdown")
        viewModelScope.launch {
            val res = when (taskKind) {
                "rewrite" -> aiService.rewriteEntry(cur?.body.orEmpty(), RewriteStyle.WARM_AND_POETIC)
                "grammar" -> aiService.rewriteEntry(cur?.body.orEmpty(), RewriteStyle.FIX_GRAMMAR)
                "bullets" -> aiService.rewriteEntry(cur?.body.orEmpty(), RewriteStyle.CONCISE)
                "markdown" -> aiService.rewriteEntry(cur?.body.orEmpty(), RewriteStyle.FORMAT_MARKDOWN)
                "summary" -> aiService.summarizeDay(listOfNotNull(cur))
                "recap" -> aiService.generateWeeklyRecap(snippets, todos.count { it.done })
                "mood" -> aiService.reflectMood(snippets)
                else -> aiService.askJournal(question, snippets)
            }
            aiBusy = false
            res.onSuccess {
                soundPlayer.playVaultUnlock()
                aiResultText = it.text
                aiTelemetryBadge = "${it.telemetry.backendUsed} • ${it.telemetry.totalLatencyMs}ms • ${it.telemetry.peakPssMb}MB PSS"
                aiOutputPreview = "${it.text}\n\n[$aiTelemetryBadge]"
                statusMessage = "AI ${taskKind.uppercase()} ready"
            }.onFailure { err ->
                aiResultText = ""
                aiTelemetryBadge = ""
                aiOutputPreview = err.message ?: "Local AI error."
                statusMessage = aiOutputPreview
            }
        }
    }

    fun applyAiToCurrentPage(replace: Boolean) {
        val clean = aiResultText.trim()
        val cur = entries.getOrNull(currentPageIndex)
        if (clean.isBlank() || cur == null) return
        soundPlayer.playVaultUnlock()
        val nextEntries = entries.map { entry ->
            if (entry.id == cur.id) {
                val nextBody = if (replace || entry.body.isBlank()) clean else "${entry.body.trimEnd()}\n\n$clean"
                entry.copy(body = nextBody)
            } else {
                entry
            }
        }
        entries = nextEntries
        persistEntries(nextEntries)
        statusMessage = if (replace) "Applied AI rewrite to page" else "Appended AI note to page"
        syncTelemetryNow()
    }

    fun importGemmaModel(uri: Uri) {
        val service = aiService as? LocalGemmaService ?: return
        aiBusy = true
        statusMessage = "Importing .litertlm model into app vault..."
        viewModelScope.launch {
            val res = service.importModelFromUri(uri)
            aiBusy = false
            res.onSuccess { bytes ->
                hasGemmaWeights = service.hasGemmaWeights()
                soundPlayer.playVaultUnlock()
                statusMessage = "Imported Gemma 3 1B (${bytes / (1024 * 1024)} MB)"
            }.onFailure { err ->
                statusMessage = "Model import failed: ${err.message}"
            }
        }
    }

    fun markDrivePromptShown() {
        showDrivePromptDialog = false
        prefs.edit().putBoolean("drive_prompt_shown", true).apply()
    }

    fun maybePromptForDriveAccess() {
        if (apiClient.accessToken != null && !hasDriveAccess && !prefs.getBoolean("drive_prompt_shown", false)) {
            showDrivePromptDialog = true
        }
    }

    fun onDriveAuthorized(context: Context, accessToken: String?) {
        val clean = accessToken?.trim().orEmpty()
        if (clean.isNotBlank()) {
            prefs.edit()
                .putString("gdrive_access_token", clean)
                .putBoolean("drive_prompt_shown", true)
                .apply()
            hasDriveAccess = true
            showDrivePromptDialog = false
            soundPlayer.playVaultUnlock()
            GDriveSyncWorker.schedule(context, wifiOnlySync)
            statusMessage = "Google Drive connected & encrypted backup started"
        } else {
            statusMessage = "Google Drive access token unavailable — retry Sync"
        }
    }

    fun triggerDriveSync(context: Context) {
        soundPlayer.playPaperClick()
        GDriveSyncWorker.schedule(context, wifiOnlySync)
        statusMessage = if (hasDriveAccess) {
            "Encrypted snapshot syncing to your Google Drive"
        } else {
            "Encrypted snapshot staged locally"
        }
    }

    fun submitBug(category: String, severity: String, description: String) {
        viewModelScope.launch {
            val res = apiClient.submitBugReport(category, severity, description)
            soundPlayer.playVaultUnlock()
            res.onSuccess {
                statusMessage = "Bug report sent to Support Team"
                profileSubView = ProfileSubView.APP_SETTINGS
            }.onFailure { err ->
                statusMessage = "Sign in first to send bug report (${err.message})"
            }
        }
    }

    fun submitReview(stars: Int, type: String, text: String) {
        viewModelScope.launch {
            val res = apiClient.submitReview(stars, type, text)
            soundPlayer.playVaultUnlock()
            res.onSuccess {
                statusMessage = "Feedback sent! Thank you!"
                profileSubView = ProfileSubView.APP_SETTINGS
            }.onFailure { err ->
                statusMessage = "Sign in first to send feedback (${err.message})"
            }
        }
    }
}
