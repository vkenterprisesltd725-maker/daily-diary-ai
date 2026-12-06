package com.dailydiary.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dailydiary.app.theme.JournalThemePreset
import com.dailydiary.app.ui.AppGate
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.ProfileSubView

@Composable
fun ProfileAndSettingsHubScreen(vm: JournalViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (vm.profileSubView) {
            ProfileSubView.HOME -> ProfileHomeView(vm)
            ProfileSubView.EDIT_PROFILE -> EditProfileView(vm)
            ProfileSubView.APP_SETTINGS -> AppSettingsView(vm)
            ProfileSubView.PRIVACY_POLICY -> PrivacyAndGemmaTermsView()
            ProfileSubView.BUG_REPORT -> BugReportView(vm)
            ProfileSubView.REVIEWS -> ReviewsView(vm)
        }
    }
}

@Composable
private fun ProfileHomeView(vm: JournalViewModel) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(vm.displayName, style = MaterialTheme.typography.titleLarge)
            Text(vm.userEmail, style = MaterialTheme.typography.bodySmall)
            Text(vm.tagline, style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                vm.soundPlayer.playPaperClick()
                vm.profileSubView = ProfileSubView.EDIT_PROFILE
            }) { Text("Edit Profile") }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Own Google Drive Encrypted Sync", style = MaterialTheme.typography.titleSmall)
            Button(onClick = { vm.triggerDriveSync(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Sync Encrypted Snapshot Now")
            }
        }
    }

    OutlinedButton(
        onClick = { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.APP_SETTINGS },
        modifier = Modifier.fillMaxWidth()
    ) { Text("App Settings (Theme, Offline AI, Sounds, Privacy, Bugs)") }

    OutlinedButton(
        onClick = { vm.soundPlayer.playVaultLock(); vm.gate = AppGate.AUTH },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Log Out") }
}

@Composable
private fun EditProfileView(vm: JournalViewModel) {
    var name by remember { mutableStateOf(vm.displayName) }
    var bio by remember { mutableStateOf(vm.tagline) }
    var phone by remember { mutableStateOf(vm.phone) }

    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio / Tagline") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = {
            vm.soundPlayer.playVaultUnlock()
            vm.displayName = name
            vm.tagline = bio
            vm.phone = phone
            vm.profileSubView = ProfileSubView.HOME
            vm.statusMessage = "Profile saved"
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Save Profile") }
}

@Composable
private fun AppSettingsView(vm: JournalViewModel) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Dark Theme (Midnight Ink)")
                Switch(checked = vm.darkTheme, onCheckedChange = { vm.soundPlayer.playPaperClick(); vm.darkTheme = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                JournalThemePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = !vm.darkTheme && vm.lightPreset == preset,
                        onClick = { vm.soundPlayer.playPaperClick(); vm.darkTheme = false; vm.lightPreset = preset },
                        label = { Text(preset.name.lowercase().replace('_', ' ')) }
                    )
                }
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Offline AI (Bundled Gemma 3 1B)")
                    Text("Switch OFF to free ~1 GB model RAM", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = vm.offlineAiEnabled, onCheckedChange = { vm.setAiToggle(it) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Custom Click & Unlock Sounds")
                Switch(checked = vm.soundsEnabled, onCheckedChange = { vm.toggleSounds(it) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Open Keyboard")
                Switch(checked = vm.autoKeyboardEnabled, onCheckedChange = { vm.autoKeyboardEnabled = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Block Screenshots (FLAG_SECURE)")
                Switch(checked = vm.flagSecureEnabled, onCheckedChange = { vm.flagSecureEnabled = it })
            }
        }
    }

    OutlinedButton(onClick = { vm.profileSubView = ProfileSubView.PRIVACY_POLICY }, modifier = Modifier.fillMaxWidth()) {
        Text("Privacy Policy & Gemma Terms")
    }
    OutlinedButton(onClick = { vm.profileSubView = ProfileSubView.BUG_REPORT }, modifier = Modifier.fillMaxWidth()) {
        Text("Report a Bug")
    }
    OutlinedButton(onClick = { vm.profileSubView = ProfileSubView.REVIEWS }, modifier = Modifier.fillMaxWidth()) {
        Text("Reviews & Suggestions")
    }
}

@Composable
private fun PrivacyAndGemmaTermsView() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zero-Knowledge & Gemma Terms", style = MaterialTheme.typography.titleMedium)
            Text("• Entries, photos, locations, and people are encrypted locally (SQLCipher + AES-256-GCM) and synced strictly to your own Google Drive appDataFolder.")
            Text("• When Offline AI is enabled, Google Gemma 3 1B runs locally via LiteRT-LM with zero cloud AI calls.")
            Text("• Redistribution & usage comply with Google Gemma Terms of Use & Prohibited Use Policy (assets/GEMMA_TERMS_OF_USE.txt).")
        }
    }
}

@Composable
private fun BugReportView(vm: JournalViewModel) {
    var category by remember { mutableStateOf("Offline AI / Gemma") }
    var severity by remember { mutableStateOf("Medium") }
    var desc by remember { mutableStateOf("") }

    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = severity, onValueChange = { severity = it }, label = { Text("Severity (Low/Medium/Critical)") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 4, modifier = Modifier.fillMaxWidth())
    Button(onClick = { if (desc.isNotBlank()) vm.submitBug(category, severity, desc) }, modifier = Modifier.fillMaxWidth()) {
        Text("Submit Bug Report")
    }
}

@Composable
private fun ReviewsView(vm: JournalViewModel) {
    var stars by remember { mutableIntStateOf(5) }
    var text by remember { mutableStateOf("") }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { n ->
            FilterChip(selected = stars == n, onClick = { stars = n }, label = { Text("$n★") })
        }
    }
    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Your review or suggestion") }, minLines = 4, modifier = Modifier.fillMaxWidth())
    Button(onClick = { if (text.isNotBlank()) vm.submitReview(stars, "Suggestion", text) }, modifier = Modifier.fillMaxWidth()) {
        Text("Send Feedback")
    }
}
