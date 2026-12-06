package com.dailydiary.app.ui

import android.content.Context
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

    private val aiPreferences = InMemoryAiPreferences(initialEnabled = true)
    val aiService: AIService = LocalGemmaService(appContext, aiPreferences)
    val soundPlayer = CozySoundPlayer(viewModelScope)
    val apiClient = BackendApiClient()

    var gate by mutableStateOf(AppGate.MAIN)
    var currentTab by mutableStateOf(MainTab.DIARY)
    var diarySubView by mutableStateOf(DiarySubView.PAGES)
    var profileSubView by mutableStateOf(ProfileSubView.HOME)

    var darkTheme by mutableStateOf(false)
    var lightPreset by mutableStateOf(JournalThemePreset.LIQUID_GLASS)
    var soundsEnabled by mutableStateOf(true)
    var autoKeyboardEnabled by mutableStateOf(true)
    var flagSecureEnabled by mutableStateOf(true)
    var biometricLockEnabled by mutableStateOf(true)
    var wifiOnlySync by mutableStateOf(true)
    var offlineAiEnabled by mutableStateOf(true)

    var userEmail by mutableStateOf("alex.morgan@gmail.com")
    var displayName by mutableStateOf("Alex Morgan")
    var tagline by mutableStateOf("Mindful journaling & daily intention")
    var phone by mutableStateOf("+91 98765 43210")
    var statusMessage by mutableStateOf<String?>(null)
    var aiOutputPreview by mutableStateOf("")
    var aiBusy by mutableStateOf(false)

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

    fun setAiToggle(enabled: Boolean) {
        soundPlayer.playPaperClick()
        offlineAiEnabled = enabled
        viewModelScope.launch {
            aiService.setAiEnabled(enabled)
            statusMessage = if (enabled) "Offline Gemma 3 1B enabled" else "Offline AI turned off (0 MB model RAM)"
        }
    }

    fun toggleSounds(enabled: Boolean) {
        soundsEnabled = enabled
        soundPlayer.enabled = enabled
        if (enabled) soundPlayer.playVaultUnlock()
    }

    fun runAiTask(taskKind: String, question: String = "") {
        if (!offlineAiEnabled) {
            aiOutputPreview = "Offline AI is switched OFF in App Settings."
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
        viewModelScope.launch {
            val res = when (taskKind) {
                "rewrite" -> aiService.rewriteEntry(cur?.body.orEmpty(), RewriteStyle.WARM_AND_POETIC)
                "summary" -> aiService.summarizeDay(listOfNotNull(cur))
                "recap" -> aiService.generateWeeklyRecap(snippets, todos.count { it.done })
                "mood" -> aiService.reflectMood(snippets)
                else -> aiService.askJournal(question, snippets)
            }
            aiBusy = false
            res.onSuccess {
                soundPlayer.playVaultUnlock()
                aiOutputPreview = "${it.text}\n\n[Offline ${it.telemetry.backendUsed} • ${it.telemetry.totalLatencyMs}ms • ${it.telemetry.peakPssMb}MB PSS]"
            }.onFailure { err ->
                aiOutputPreview = err.message ?: "Offline model unavailable (ensure gemma3-1b-it-int4.litertlm is bundled)."
            }
        }
    }

    fun setupVaultWithPassphrase(passphrase: String) {
        val dek = VaultCryptoEngine.generateDek()
        val kek = VaultCryptoEngine.deriveKek(passphrase, userEmail, "demo-gmail-salt")
        val wrapped = VaultCryptoEngine.wrapDek(dek, kek)
        viewModelScope.launch {
            apiClient.putVaultHeader(wrapped, "demo-gmail-salt")
            soundPlayer.playVaultUnlock()
            gate = AppGate.MAIN
            statusMessage = "Zero-knowledge Vault unlocked"
        }
    }

    fun triggerDriveSync(context: Context) {
        soundPlayer.playPaperClick()
        GDriveSyncWorker.schedule(context, wifiOnlySync)
        statusMessage = "Encrypted backup queued for own Google Drive"
    }

    fun submitBug(category: String, severity: String, description: String) {
        viewModelScope.launch {
            apiClient.submitBugReport(category, severity, description)
            soundPlayer.playVaultUnlock()
            statusMessage = "Bug report submitted"
            profileSubView = ProfileSubView.APP_SETTINGS
        }
    }

    fun submitReview(stars: Int, type: String, text: String) {
        viewModelScope.launch {
            apiClient.submitReview(stars, type, text)
            soundPlayer.playVaultUnlock()
            statusMessage = "Thank you for your feedback!"
            profileSubView = ProfileSubView.APP_SETTINGS
        }
    }
}
