package com.dailydiary.app.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import com.dailydiary.app.audio.CozySoundPlayer
import com.dailydiary.app.crypto.VaultCryptoEngine
import com.dailydiary.app.data.drive.GDriveSyncWorker
import com.dailydiary.app.data.network.BackendApiClient
import com.dailydiary.app.theme.JournalThemePreset
import kotlinx.coroutines.launch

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
    val photoNames: List<String>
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
    val dateLabel: String,
    val phone: String,
    val wish: String,
    val remind9Am: Boolean
)

data class EventUi(
    val id: String,
    val month: String,
    val day: String,
    val title: String,
    val time: String,
    val location: String
)

enum class AppGate { AUTH, VAULT_SETUP, LOCKED, MAIN }
enum class MainTab { DIARY, TODOS, EVENTS, PROFILE }
enum class DiarySubView { PAGES, WEEKLY_RECAP, PEOPLE }
enum class ProfileSubView { HOME, EDIT_PROFILE, APP_SETTINGS, PRIVACY_POLICY, BUG_REPORT, REVIEWS }

class JournalViewModel(
    appContext: Context
) : ViewModel() {

    private val prefs = appContext.applicationContext.getSharedPreferences("daily_diary_session", Context.MODE_PRIVATE)
    private val aiPreferences = InMemoryAiPreferences(initialEnabled = prefs.getBoolean("ai_enabled", true))
    val aiService: AIService = LocalGemmaService(appContext, aiPreferences)
    val soundPlayer = CozySoundPlayer(viewModelScope)
    val apiClient = BackendApiClient()

    val deviceId: String = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        ?: "android-${Build.MODEL.filter { it.isLetterOrDigit() }}"
    val deviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    var vaultPin by mutableStateOf(prefs.getString("vault_pin", "2580") ?: "2580")
    var isSignedIn by mutableStateOf(prefs.getBoolean("signed_in", false))

    var gate by mutableStateOf(
        when {
            !prefs.getBoolean("signed_in", false) -> AppGate.AUTH
            !prefs.getBoolean("vault_ready", false) -> AppGate.VAULT_SETUP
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
    var phone by mutableStateOf(prefs.getString("phone", "+91 98765 43210") ?: "+91 98765 43210")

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

    var currentPageIndex by mutableStateOf(0)
    var diarySearchOpen by mutableStateOf(false)
    var diarySearchQuery by mutableStateOf("")
    var personFilterId by mutableStateOf<String?>(null)

    init {
        apiClient.accessToken = prefs.getString("access_token", null)
    }

    var persons by mutableStateOf(
        listOf(
            PersonUi("p1", "Rohan Mehta", "Best Friend", "Co-brainstormed the app idea. Birthday Dec 06."),
            PersonUi("p2", "Ananya Sharma", "Sister", "Weekend walks & book club."),
            PersonUi("p3", "Dr. Verma", "Mentor", "Zero-knowledge security advisor."),
            PersonUi("p4", "The Morning Barista", "Character", "Recurring character at Hearthstone Cafe.")
        )
    )

    var entries by mutableStateOf(
        listOf(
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
    )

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

    var events by mutableStateOf(
        listOf(
            EventUi("ev1", "DEC", "06", "Morning Reflection Retreat", "9:00 AM - 12:00 PM", "Community Garden"),
            EventUi("ev2", "DEC", "14", "Book Club: Slow Living", "7:00 PM - 8:30 PM", "Hearthstone Cafe")
        )
    )

    var birthdays by mutableStateOf(
        listOf(
            BirthdayUi("b1", "Rohan Mehta", "Dec 06 (Today)", "+919876543210", "Happy Birthday Rohan! Wishing you a calm and joyful year ahead!", true),
            BirthdayUi("b2", "Priya Nair", "Dec 11", "+919811223344", "Happy Birthday Priya! Hope your special day brings lots of smiles!", true)
        )
    )

    fun signInWithGoogleToken(idToken: String) {
        authBusy = true
        authError = null
        viewModelScope.launch {
            val res = apiClient.signInWithGoogle(idToken, deviceId, deviceName)
            authBusy = false
            res.onSuccess { json ->
                applyAuthResponse(json)
                soundPlayer.playVaultUnlock()
                gate = if (prefs.getBoolean("vault_ready", false)) AppGate.MAIN else AppGate.VAULT_SETUP
                statusMessage = "Signed in with Google ($userEmail)"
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
                applyAuthResponse(json)
                soundPlayer.playVaultUnlock()
                gate = if (prefs.getBoolean("vault_ready", false)) AppGate.MAIN else AppGate.VAULT_SETUP
                statusMessage = "Verified & signed in ($userEmail)"
            }.onFailure { err ->
                authError = "OTP verification failed: ${err.message}"
            }
        }
    }

    fun continueLocalOfflineMode() {
        soundPlayer.playPaperClick()
        if (userEmail.isBlank()) userEmail = "local.author@dailydiary.app"
        isSignedIn = true
        prefs.edit()
            .putBoolean("signed_in", true)
            .putString("user_email", userEmail)
            .apply()
        gate = if (prefs.getBoolean("vault_ready", false)) AppGate.MAIN else AppGate.VAULT_SETUP
    }

    private fun applyAuthResponse(json: org.json.JSONObject) {
        val token = json.optString("accessToken", "")
        val userObj = json.optJSONObject("user")
        val email = userObj?.optString("email", userEmail) ?: userEmail
        val name = userObj?.optString("displayName", "").orEmpty()
            .ifBlank { email.substringBefore("@").replaceFirstChar { it.uppercase() } }
        apiClient.accessToken = token.ifBlank { null }
        userEmail = email
        displayName = name
        isSignedIn = true
        prefs.edit()
            .putBoolean("signed_in", true)
            .putString("access_token", token)
            .putString("user_email", email)
            .putString("display_name", name)
            .apply()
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

    fun saveProfile(name: String, bio: String, phoneNum: String) {
        soundPlayer.playVaultUnlock()
        displayName = name.trim().ifBlank { displayName }
        tagline = bio.trim()
        phone = phoneNum.trim()
        prefs.edit()
            .putString("display_name", displayName)
            .putString("tagline", tagline)
            .putString("phone", phone)
            .apply()
        profileSubView = ProfileSubView.HOME
        statusMessage = "Profile updated"
    }

    fun setupVaultWithPassphrase(passphrase: String, customPin: String) {
        val cleanPin = customPin.filter { it.isDigit() }.take(4).padEnd(4, '0')
        vaultPin = cleanPin
        val dek = VaultCryptoEngine.generateDek()
        val salt = java.util.Base64.getEncoder().encodeToString(VaultCryptoEngine.generateDek().copyOf(16))
        val kek = VaultCryptoEngine.deriveKek(passphrase.ifBlank { cleanPin }, userEmail.ifBlank { "local@user" }, salt)
        val wrapped = VaultCryptoEngine.wrapDek(dek, kek)
        prefs.edit()
            .putBoolean("vault_ready", true)
            .putString("vault_pin", cleanPin)
            .putString("wrapped_dek", wrapped)
            .apply()
        viewModelScope.launch {
            if (apiClient.accessToken != null) {
                apiClient.putVaultHeader(wrapped, salt)
            }
            soundPlayer.playVaultUnlock()
            gate = AppGate.MAIN
            statusMessage = "Vault locked with PIN •••• & AES-256"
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
        entries = entries.map { entry ->
            if (entry.id == cur.id) {
                val nextBody = if (replace || entry.body.isBlank()) clean else "${entry.body.trimEnd()}\n\n$clean"
                entry.copy(body = nextBody)
            } else {
                entry
            }
        }
        statusMessage = if (replace) "Applied AI rewrite to page" else "Appended AI note to page"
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

    fun triggerDriveSync(context: Context) {
        soundPlayer.playPaperClick()
        GDriveSyncWorker.schedule(context, wifiOnlySync)
        statusMessage = "Encrypted backup queued for own Google Drive"
    }

    fun submitBug(category: String, severity: String, description: String) {
        viewModelScope.launch {
            val res = apiClient.submitBugReport(category, severity, description)
            soundPlayer.playVaultUnlock()
            res.onSuccess {
                statusMessage = "Bug report sent to OCI Admin Console"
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
