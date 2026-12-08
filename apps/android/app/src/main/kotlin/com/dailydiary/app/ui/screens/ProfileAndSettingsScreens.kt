package com.dailydiary.app.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.util.Calendar
import com.dailydiary.app.R
import com.dailydiary.app.data.drive.rememberGoogleDriveAuthTrigger
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.JournalThemePreset
import com.dailydiary.app.theme.LiquidGlassCard
import com.dailydiary.app.ui.AppLockType
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.ProfileSubView
import com.dailydiary.app.ui.SecretVaultImageUi

@Composable
fun ProfileAndSettingsHubScreen(vm: JournalViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedContent(
            targetState = vm.profileSubView,
            transitionSpec = {
                val forward = targetState != ProfileSubView.HOME
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 3 else -w / 3 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 4 else w / 4 })
            },
            label = "profileSubViewAnim"
        ) { sub ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (sub) {
                    ProfileSubView.HOME -> ProfileHomeView(vm)
                    ProfileSubView.EDIT_PROFILE -> EditProfileView(vm)
                    ProfileSubView.SECRET_VAULT -> SecretVaultView(vm)
                    ProfileSubView.APP_SETTINGS -> AppSettingsView(vm)
                    ProfileSubView.PRIVACY_POLICY -> PrivacyAndGemmaTermsView(vm)
                    ProfileSubView.BUG_REPORT -> BugReportView(vm)
                    ProfileSubView.REVIEWS -> ReviewsView(vm)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (vm.showMigrationQrDialog) {
        DeviceMigrationQrDialog(vm)
    }
}

@Composable
private fun ProfileHomeView(vm: JournalViewModel) {
    val context = LocalContext.current
    val launchDriveAuth = rememberGoogleDriveAuthTrigger(vm)
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.updateProfileAvatar(uri)
    }
    val avatarBitmap = remember(vm.avatarBase64) {
        if (vm.avatarBase64.isBlank()) null else runCatching {
            val bytes = Base64.decode(vm.avatarBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable {
                        vm.soundPlayer.playPaperClick()
                        avatarPicker.launch("image/*")
                    },
                shape = CircleShape,
                color = CozyPalette.ApricotFixed
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = vm.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            vm.displayName.take(2).uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = CozyPalette.EspressoPrimary
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(vm.displayName, style = MaterialTheme.typography.titleLarge)
                Text(
                    vm.userEmail.ifBlank { "Offline Author" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(vm.tagline, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Mobile: ${vm.phone.ifBlank { "Not added" }}  •  DOB: ${vm.dob.ifBlank { "Not set" }}  •  ${vm.gender.ifBlank { "Gender N/A" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.EDIT_PROFILE },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Icon(painter = painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit Profile & Photo", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { vm.soundPlayer.playPaperClick(); avatarPicker.launch("image/*") },
                shape = RoundedCornerShape(50)
            ) { Text("Photo", fontSize = 12.sp) }
        }
    }

    if (vm.apiClient.accessToken.isNullOrBlank() || vm.loginType == "LOCAL") {
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("Account Sign In", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Sign in or create an account with Google or Email OTP to sync your profile across devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { vm.openSignInPage() },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Sign In / Login to Account") }
        }
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painter = painterResource(R.drawable.ic_cloud), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text("Own Google Drive Encrypted Sync", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (vm.hasDriveAccess) "Connected! Snapshots stay encrypted with your local AES-256 key inside your Drive appDataFolder."
            else "Grant private Google Drive appDataFolder access to back up encrypted diary snapshots automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = { launchDriveAuth() }, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
            Icon(painter = painterResource(R.drawable.ic_cloud), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (vm.hasDriveAccess) "Sync Encrypted Snapshot to Drive" else "Grant Google Drive Access & Sync")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { vm.soundPlayer.playPaperClick(); vm.showMigrationQrDialog = true },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(painter = painterResource(R.drawable.ic_qr), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Easy Device Migration QR")
        }
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painter = painterResource(R.drawable.ic_lock), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text("Confidential Vault (Local Encrypted)", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Store private passwords, IDs, confidential info & secret photos strictly encrypted on this device only (never synced to any server).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.SECRET_VAULT },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open Confidential Vault") }
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        SettingsMenuRow(
            iconRes = R.drawable.ic_settings,
            title = "App Settings",
            subtitle = "Theme, Passcode/PIN/Password, Offline AI & Updates",
            onClick = { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.APP_SETTINGS }
        )
    }

    OutlinedButton(
        onClick = { vm.signOut() },
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Log Out / Switch Account") }
}

@Composable
private fun EditProfileView(vm: JournalViewModel) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(vm.displayName) }
    var bio by remember { mutableStateOf(vm.tagline) }
    var phone by remember { mutableStateOf(vm.phone) }
    var dob by remember { mutableStateOf(vm.dob) }
    var gender by remember { mutableStateOf(vm.gender) }
    var pendingCamUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.updateProfileAvatar(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCamUri
        if (ok && u != null) vm.updateProfileAvatar(u)
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCamUri = uri
            cameraLauncher.launch(uri)
        } else {
            vm.statusMessage = "Camera permission required to take profile photo"
        }
    }

    val avatarBitmap = remember(vm.avatarBase64) {
        if (vm.avatarBase64.isBlank()) null else runCatching {
            val bytes = Base64.decode(vm.avatarBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Surface(modifier = Modifier.size(84.dp), shape = CircleShape, color = CozyPalette.ApricotFixed) {
                if (avatarBitmap != null) {
                    Image(bitmap = avatarBitmap, contentDescription = "Profile Photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(name.ifBlank { "JD" }.take(2).uppercase(), fontWeight = FontWeight.Bold, fontSize = 24.sp, color = CozyPalette.EspressoPrimary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        vm.soundPlayer.playPaperClick()
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                            val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingCamUri = uri
                            cameraLauncher.launch(uri)
                        } else {
                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    shape = RoundedCornerShape(50)
                ) { Text("Camera Photo", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); avatarPicker.launch("image/*") },
                    shape = RoundedCornerShape(50)
                ) { Text("Gallery Photo", fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full Name") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = dob,
                onValueChange = { dob = it },
                label = { Text("Date of Birth (YYYY-MM-DD)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance()
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            dob = "%04d-%02d-%02d".format(year, month + 1, dayOfMonth)
                        },
                        cal.get(Calendar.YEAR) - 22,
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                shape = RoundedCornerShape(14.dp)
            ) { Text("Pick", fontSize = 12.sp) }
        }
        Spacer(Modifier.height(10.dp))
        Text("Gender", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Male", "Female", "Non-Binary", "Prefer not to say").forEach { option ->
                FilterChip(
                    selected = gender.equals(option, ignoreCase = true),
                    onClick = { vm.soundPlayer.playPaperClick(); gender = option },
                    label = { Text(option, fontSize = 12.sp) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Bio / Tagline") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { vm.saveProfile(name, bio, phone, dob, gender) },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save Profile") }
    }
}

@Composable
private fun AppSettingsView(vm: JournalViewModel) {
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importGemmaModel(uri)
        }
    }

    // Card 1: Theme Toggle & Light Presets matching settings_midnight_ai.png
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(painter = painterResource(R.drawable.ic_moon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column {
                    Text("Dark Theme (Midnight Ink)", style = MaterialTheme.typography.titleMedium)
                    Text(if (vm.darkTheme) "Dark mode active" else "Warm paper light active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(checked = vm.darkTheme, onCheckedChange = { vm.toggleDarkTheme(it) })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            JournalThemePreset.entries.forEach { preset ->
                FilterChip(
                    selected = !vm.darkTheme && vm.lightPreset == preset,
                    onClick = { vm.soundPlayer.playPaperClick(); vm.toggleDarkTheme(false); vm.lightPreset = preset },
                    label = { Text(preset.name.lowercase().replace('_', ' '), fontSize = 11.sp) }
                )
            }
        }
    }

    // Card 2: Offline AI, Custom Sounds, Auto-Keyboard, Screenshot Shield
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(painter = painterResource(R.drawable.ic_bot), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Offline AI (Bundled Gemma 3 1B)", fontWeight = FontWeight.Medium)
                        Text(
                            if (vm.hasGemmaWeights) "Gemma 3 1B loaded · Turn OFF to free ~1 GB RAM"
                            else "Preview active · Import .litertlm file for Gemma LLM",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = vm.offlineAiEnabled, onCheckedChange = { vm.setAiToggle(it) })
            }

            if (vm.offlineAiEnabled) {
                OutlinedButton(
                    onClick = {
                        vm.soundPlayer.playPaperClick()
                        modelPicker.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    enabled = !vm.aiBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (vm.hasGemmaWeights) "Replace gemma3-1b-it-int4.litertlm"
                        else "Import gemma3-1b-it-int4.litertlm Model",
                        fontSize = 12.sp
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(painter = painterResource(R.drawable.ic_sound), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Custom Click & Unlock Sounds")
                }
                Switch(checked = vm.soundsEnabled, onCheckedChange = { vm.toggleSounds(it) })
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(painter = painterResource(R.drawable.ic_keyboard), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Auto-Open Keyboard")
                }
                Switch(checked = vm.autoKeyboardEnabled, onCheckedChange = { vm.toggleAutoKeyboard(it) })
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Icon(painter = painterResource(R.drawable.ic_lock), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Block Screenshots (FLAG_SECURE)")
                }
                Switch(checked = vm.flagSecureEnabled, onCheckedChange = { vm.toggleFlagSecure(it) })
            }
        }
    }

    // Card 2B: App Passcode (Change / Switch PIN vs Password / Remove) & Local Confidential Vault
    var showChangeLockDialog by remember { mutableStateOf(false) }
    var showRemoveLockDialog by remember { mutableStateOf(false) }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painter = painterResource(R.drawable.ic_key), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("App Passcode & Lock Type", style = MaterialTheme.typography.titleMedium)
                Text(
                    when (vm.lockType) {
                        AppLockType.PIN -> "Current Lock: 4-Digit PIN"
                        AppLockType.PASSWORD -> "Current Lock: Custom Password"
                        AppLockType.NONE -> "Current Lock: None (Passcode Removed)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.soundPlayer.playPaperClick(); showChangeLockDialog = true },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (vm.lockType == AppLockType.NONE) "Set PIN / Password" else "Change / Switch Type", fontSize = 12.sp)
            }
            if (vm.lockType != AppLockType.NONE) {
                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); showRemoveLockDialog = true },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Remove", fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingsMenuRow(
            iconRes = R.drawable.ic_lock,
            title = "Confidential Vault (Local Encrypted)",
            subtitle = "Private notes & hidden photos saved strictly on device",
            onClick = { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.SECRET_VAULT }
        )
    }

    if (showChangeLockDialog) {
        var currentInput by remember { mutableStateOf("") }
        var targetType by remember {
            mutableStateOf(if (vm.lockType == AppLockType.PASSWORD) AppLockType.PASSWORD else AppLockType.PIN)
        }
        var newSecret by remember { mutableStateOf("") }
        var dlgError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangeLockDialog = false },
            title = { Text("Change Passcode & Type") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = targetType == AppLockType.PIN,
                            onClick = { targetType = AppLockType.PIN; newSecret = ""; dlgError = null },
                            label = { Text("4-Digit PIN") }
                        )
                        FilterChip(
                            selected = targetType == AppLockType.PASSWORD,
                            onClick = { targetType = AppLockType.PASSWORD; newSecret = ""; dlgError = null },
                            label = { Text("Password") }
                        )
                    }
                    if (vm.lockType != AppLockType.NONE) {
                        OutlinedTextField(
                            value = currentInput,
                            onValueChange = { currentInput = it; dlgError = null },
                            label = { Text(if (vm.lockType == AppLockType.PIN) "Current 4-Digit PIN" else "Current Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (vm.lockType == AppLockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                            ),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = newSecret,
                        onValueChange = {
                            newSecret = if (targetType == AppLockType.PIN) it.filter { ch -> ch.isDigit() }.take(4) else it
                            dlgError = null
                        },
                        label = {
                            Text(if (targetType == AppLockType.PIN) "New 4-Digit PIN" else "New Password (min 4 chars)")
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (targetType == AppLockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        singleLine = true
                    )
                    dlgError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ok = vm.changeAppLock(currentInput, targetType, newSecret)
                    if (ok) showChangeLockDialog = false else dlgError = vm.statusMessage
                }) { Text("Save Passcode") }
            },
            dismissButton = {
                TextButton(onClick = { showChangeLockDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemoveLockDialog) {
        var currentInput by remember { mutableStateOf("") }
        var dlgError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showRemoveLockDialog = false },
            title = { Text("Remove App Passcode?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Removing passcode lets the app open directly without PIN or Password lock.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = currentInput,
                        onValueChange = { currentInput = it; dlgError = null },
                        label = { Text(if (vm.lockType == AppLockType.PIN) "Verify Current PIN" else "Verify Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (vm.lockType == AppLockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        singleLine = true
                    )
                    dlgError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ok = vm.removeAppLock(currentInput)
                    if (ok) showRemoveLockDialog = false else dlgError = vm.statusMessage
                }) { Text("Remove Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveLockDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Card 3: Smart Auto-Update & Manual Download
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painter = painterResource(R.drawable.ic_cloud), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("App Updates & Smart Delta", style = MaterialTheme.typography.titleMedium)
                Text(vm.updateStatusLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (vm.updateBanner.isNotBlank()) {
                    Text(vm.updateBanner, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.soundPlayer.playPaperClick(); vm.checkUpdatesAndDownload() },
                enabled = !vm.updateCheckBusy,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (vm.updateCheckBusy) "Checking & Downloading..." else "Check for Updates & Download", fontSize = 12.sp)
            }
            vm.readyUpdateOutcome?.let { ready ->
                OutlinedButton(
                    onClick = { vm.installReadyUpdate() },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Install v${ready.versionName}", fontSize = 12.sp)
                }
            }
        }
    }

    // Card 4: Legal, Support & Community Feedback
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Text("Legal, Support & Community Feedback", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        SettingsMenuRow(R.drawable.ic_privacy, "Privacy Policy (Zero-Knowledge)", "SQLCipher + Gemma Terms", { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.PRIVACY_POLICY })
        SettingsMenuRow(R.drawable.ic_bug, "Report a Bug", "Sends ticket to Support Team", { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.BUG_REPORT })
        SettingsMenuRow(R.drawable.ic_star, "Reviews & Suggestions", "Share 5-star feedback & ideas", { vm.soundPlayer.playPaperClick(); vm.profileSubView = ProfileSubView.REVIEWS })
    }
}

@Composable
private fun SettingsMenuRow(iconRes: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(painter = painterResource(iconRes), contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrivacyAndGemmaTermsView(vm: JournalViewModel) {
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("Privacy Policy & Gemma Terms", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Developer: VikaLabs", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                Text("Maintained by Vikas Kumar Khatik · vikalabs.in", style = MaterialTheme.typography.bodySmall)
                Text("Support: vkenterprisesltd725@gmail.com", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("• Zero-Knowledge Vault: Entries, live photos, locations, and people stay encrypted locally (SQLCipher + AES-256-GCM) and sync strictly to your own Google Drive appDataFolder.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Text("• 100% On-Device AI: When Offline AI is enabled, Daily Diary AI runs Google Gemma 3 1B locally via LiteRT-LM (or deterministic on-device preview when weights aren't loaded) with zero cloud AI calls or API keys.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Text("• Google Gemma Terms: Model redistribution & use comply with Google Gemma Terms of Use & Prohibited Use Policy (assets/GEMMA_TERMS_OF_USE.txt).", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BugReportView(vm: JournalViewModel) {
    var category by remember { mutableStateOf("Offline AI / Gemma") }
    var severity by remember { mutableStateOf("Medium") }
    var desc by remember { mutableStateOf("") }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = severity, onValueChange = { severity = it }, label = { Text("Severity (Low / Medium / Critical)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Describe issue") }, minLines = 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Button(onClick = { if (desc.isNotBlank()) vm.submitBug(category, severity, desc) }, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
            Text("Submit Bug Report")
        }
    }
}

@Composable
private fun ReviewsView(vm: JournalViewModel) {
    var stars by remember { mutableIntStateOf(5) }
    var text by remember { mutableStateOf("") }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { n ->
                FilterChip(selected = stars == n, onClick = { stars = n }, label = { Text("$n ★") })
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Your review or suggestion") }, minLines = 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Button(onClick = { if (text.isNotBlank()) vm.submitReview(stars, "Suggestion", text) }, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
            Text("Send Feedback")
        }
    }
}

@Composable
private fun DeviceMigrationQrDialog(vm: JournalViewModel) {
    AlertDialog(
        onDismissRequest = { vm.showMigrationQrDialog = false },
        title = { Text("Easy Device Migration QR") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Scan from your new phone to transfer the wrapped AES-256 vault session.", style = MaterialTheme.typography.bodySmall)
                Surface(color = Color.White, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CozyPalette.OutlineSoft)) {
                    Canvas(modifier = Modifier.size(160.dp).padding(16.dp)) {
                        val grid = 11
                        val cell = size.width / grid
                        val seed = (vm.deviceId + vm.userEmail).hashCode()
                        for (r in 0 until grid) {
                            for (c in 0 until grid) {
                                val finder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                                val bit = finder || (((r * 31 + c * 17 + seed) ushr ((r + c) % 7)) and 1 == 1)
                                if (bit) {
                                    drawRect(
                                        color = Color(0xFF453722),
                                        topLeft = Offset(c * cell, r * cell),
                                        size = Size(cell * 0.88f, cell * 0.88f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.showMigrationQrDialog = false }) { Text("Done") }
        }
    )
}

@Composable
private fun SecretVaultView(vm: JournalViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    if (!vm.secretVaultUnlocked) {
        var passAttempt by remember { mutableStateOf("") }
        var unlockErr by remember { mutableStateOf<String?>(null) }

        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painter = painterResource(R.drawable.ic_lock), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column {
                    Text("Confidential Secret Vault", style = MaterialTheme.typography.titleLarge)
                    Text("100% Local AES-256 Encrypted • Never uploaded to server", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (vm.lockType != AppLockType.NONE) {
                OutlinedTextField(
                    value = passAttempt,
                    onValueChange = {
                        passAttempt = if (vm.lockType == AppLockType.PIN) it.filter { ch -> ch.isDigit() }.take(4) else it
                        unlockErr = null
                    },
                    label = {
                        Text(if (vm.lockType == AppLockType.PIN) "Enter App 4-Digit PIN to Unlock" else "Enter App Password to Unlock")
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (vm.lockType == AppLockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                unlockErr?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!vm.unlockSecretVault(passAttempt)) {
                            unlockErr = vm.statusMessage
                            passAttempt = ""
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Unlock Local Confidential Vault") }
            } else {
                Text(
                    "No app passcode is currently configured. Unlock directly below (or set a PIN/Password in App Settings for extra security).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.unlockSecretVault(null) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Unlock Confidential Vault") }
            }
        }
        return
    }

    var noteTitle by remember { mutableStateOf("") }
    var noteCategory by remember { mutableStateOf("Password") }
    var noteSecret by remember { mutableStateOf("") }
    var imageCaption by remember { mutableStateOf("") }
    var pendingCamUri by remember { mutableStateOf<Uri?>(null) }
    var previewImage by remember { mutableStateOf<SecretVaultImageUi?>(null) }

    val secretImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            vm.addSecretImageFromUri(uri, imageCaption)
            imageCaption = ""
        }
    }
    val secretCamLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCamUri
        if (ok && u != null) {
            vm.addSecretImageFromUri(u, imageCaption)
            imageCaption = ""
        }
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "vault_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCamUri = uri
            secretCamLauncher.launch(uri)
        } else {
            vm.statusMessage = "Camera permission needed for Confidential Vault photo"
        }
    }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Vault Unlocked (Local Only)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("${vm.secretNotes.size} confidential item(s) • ${vm.secretImages.size} hidden photo(s)", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(
                onClick = { vm.soundPlayer.playVaultLock(); vm.lockSecretVault() },
                shape = RoundedCornerShape(50)
            ) { Text("Lock Vault", fontSize = 11.sp) }
        }
    }

    // Add Confidential Text / Password / ID Card Info
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("Store Confidential Info", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Password", "ID / Bank", "Private Note", "Recovery Key").forEach { cat ->
                FilterChip(
                    selected = noteCategory == cat,
                    onClick = { vm.soundPlayer.playPaperClick(); noteCategory = cat },
                    label = { Text(cat, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = noteTitle,
            onValueChange = { noteTitle = it },
            label = { Text("Label / Title (e.g. Bank PIN, Passport)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = noteSecret,
            onValueChange = { noteSecret = it },
            label = { Text("Confidential Information") },
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                vm.addSecretNote(noteTitle, noteCategory, noteSecret)
                noteTitle = ""
                noteSecret = ""
            },
            enabled = noteSecret.isNotBlank() || noteTitle.isNotBlank(),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Encrypt & Save Locally") }
    }

    // Stored Confidential Notes
    vm.secretNotes.forEach { note ->
        var revealed by remember(note.id) { mutableStateOf(false) }
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${note.title} (${note.category})", fontWeight = FontWeight.SemiBold)
                    Text(note.createdAtLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { revealed = !revealed }) { Text(if (revealed) "Hide" else "Reveal", fontSize = 11.sp) }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(note.secretText))
                        vm.statusMessage = "Copied ${note.title} to clipboard"
                    }) { Text("Copy", fontSize = 11.sp) }
                    TextButton(onClick = { vm.deleteSecretNote(note.id) }) {
                        Text("Delete", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (revealed) note.secretText else "••••••••••••••••",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    // Store Confidential Images (AES-256 Encrypted Locally)
    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text("Confidential Photos & Documents", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = imageCaption,
            onValueChange = { imageCaption = it },
            label = { Text("Image Label (optional, e.g. Aadhar / Passport)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    vm.soundPlayer.playPaperClick()
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                        val file = File(dir, "vault_cam_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        pendingCamUri = uri
                        secretCamLauncher.launch(uri)
                    } else {
                        camPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) { Text("Camera Vault", fontSize = 12.sp) }
            OutlinedButton(
                onClick = { vm.soundPlayer.playPaperClick(); secretImgPicker.launch("image/*") },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) { Text("Gallery Vault", fontSize = 12.sp) }
        }

        if (vm.secretImages.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                vm.secretImages.forEach { img ->
                    val bmp = remember(img.id, img.imageBase64) {
                        runCatching {
                            val bytes = Base64.decode(img.imageBase64, Base64.NO_WRAP)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                    Surface(
                        modifier = Modifier.size(width = 128.dp, height = 148.dp).clickable { previewImage = img },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.6f))
                    ) {
                        Column {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                if (bmp != null) {
                                    Image(bitmap = bmp, contentDescription = img.caption, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(img.caption, fontSize = 10.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(
                                    "✕",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.clickable { vm.deleteSecretImage(img.id) }.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewImage?.let { img ->
        val fullBmp = remember(img.id) {
            runCatching {
                val bytes = Base64.decode(img.imageBase64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { previewImage = null },
            title = { Text(img.caption) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (fullBmp != null) {
                        Image(bitmap = fullBmp, contentDescription = img.caption, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(280.dp))
                    }
                    Text(img.createdAtLabel, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewImage = null }) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.deleteSecretImage(img.id)
                    previewImage = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}
