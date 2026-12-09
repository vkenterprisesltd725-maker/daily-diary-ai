package com.dailydiary.app.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.content.ContextCompat
import java.util.Calendar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.dailydiary.app.BuildConfig
import com.dailydiary.app.R
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.LiquidGlassCard
import com.dailydiary.app.ui.AppGate
import com.dailydiary.app.ui.AppLockType
import com.dailydiary.app.ui.JournalViewModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(vm: JournalViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val otpFocus = remember { FocusRequester() }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var signUpMode by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(84.dp),
            shape = RoundedCornerShape(24.dp),
            color = CozyPalette.ApricotFixed,
            shadowElevation = 6.dp
        ) {
            Image(
                painter = painterResource(R.drawable.brand_logo),
                contentDescription = "Daily Diary AI Logo",
                modifier = Modifier.fillMaxSize().padding(6.dp)
            )
        }

        Spacer(Modifier.height(14.dp))
        Text("Reflections", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Sign In or Login • Works for Every Account",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !signUpMode,
                onClick = { vm.soundPlayer.playPaperClick(); signUpMode = false },
                label = { Text("Sign In / Login") }
            )
            FilterChip(
                selected = signUpMode,
                onClick = { vm.soundPlayer.playPaperClick(); signUpMode = true },
                label = { Text("Create Account") }
            )
        }
        Spacer(Modifier.height(14.dp))

        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (signUpMode) "Continue with Google checks your account — new users complete profile once; registered users log in directly"
                    else "Sign in directly with your registered Google or Email account",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        vm.soundPlayer.playPaperClick()
                        scope.launch {
                            vm.authBusy = true
                            vm.authError = null
                            try {
                                val cm = CredentialManager.create(context)
                                val googleIdOption = GetGoogleIdOption.Builder()
                                    .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                                    .setFilterByAuthorizedAccounts(false)
                                    .setAutoSelectEnabled(false)
                                    .build()
                                val result = try {
                                    cm.getCredential(
                                        request = GetCredentialRequest.Builder()
                                            .addCredentialOption(googleIdOption)
                                            .build(),
                                        context = context
                                    )
                                } catch (_: Exception) {
                                    val fallbackOption = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                                        .build()
                                    cm.getCredential(
                                        request = GetCredentialRequest.Builder()
                                            .addCredentialOption(fallbackOption)
                                            .build(),
                                        context = context
                                    )
                                }
                                val cred = result.credential
                                if (cred is CustomCredential &&
                                    cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                ) {
                                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                                    vm.signInWithGoogleToken(googleCred.idToken)
                                } else {
                                    vm.authBusy = false
                                    vm.authError = "Unsupported credential returned."
                                }
                            } catch (e: Exception) {
                                vm.authBusy = false
                                vm.authError = "Google Sign-In failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
                            }
                        }
                    },
                    enabled = !vm.authBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (vm.darkTheme) CozyPalette.AntiqueGold else CozyPalette.EspressoPrimary,
                        contentColor = if (vm.darkTheme) Color(0xFF251A07) else Color.White
                    )
                ) {
                    if (vm.authBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_google),
                            contentDescription = "Google",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
                    Text("  or Mail OTP  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
                }

                OutlinedTextField(
                    value = vm.userEmail,
                    onValueChange = { vm.userEmail = it },
                    label = { Text("Email Address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!otpSent) {
                    OutlinedButton(
                        onClick = { vm.requestMailOtp(vm.userEmail) { otpSent = true } },
                        enabled = !vm.authBusy,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Send 6-Digit Mail OTP") }
                } else {
                    LaunchedEffect(Unit) {
                        if (vm.autoKeyboardEnabled) {
                            otpFocus.requestFocus()
                            keyboard?.show()
                        }
                    }
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { if (it.length <= 6) otpCode = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Enter 6-Digit OTP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().focusRequester(otpFocus)
                    )
                    Button(
                        onClick = { vm.verifyMailOtp(vm.userEmail, otpCode) },
                        enabled = !vm.authBusy && otpCode.length == 6,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Verify OTP & Continue") }
                }

                vm.authError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                TextButton(
                    onClick = { vm.continueLocalOfflineMode() },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        if (vm.hasVaultReady) "Back to Offline Vault" else "Continue Without Sign In (Offline)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileOnboardingScreen(vm: JournalViewModel) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(vm.displayName) }
    var phone by remember { mutableStateOf(vm.phone) }
    var dob by remember { mutableStateOf(vm.dob) }
    var gender by remember { mutableStateOf(vm.gender) }
    var bio by remember { mutableStateOf(vm.tagline) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.updateProfileAvatar(uri)
    }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        vm.completeCameraCapture(ok)
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            camLauncher.launch(vm.prepareCameraCapture(context, target = "AVATAR"))
        } else {
            vm.statusMessage = "Camera permission needed to take profile photo"
        }
    }

    val avatarBmp = remember(vm.avatarBase64) {
        if (vm.avatarBase64.isBlank()) null else runCatching {
            val bytes = Base64.decode(vm.avatarBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("Complete Your Profile", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Add your photo, mobile number, DOB, and gender to set up your journal account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Surface(modifier = Modifier.size(84.dp), shape = CircleShape, color = CozyPalette.ApricotFixed) {
                    if (avatarBmp != null) {
                        Image(bitmap = avatarBmp, contentDescription = "Profile Picture", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(name.ifBlank { "JD" }.take(2).uppercase(), fontWeight = FontWeight.Bold, fontSize = 24.sp, color = CozyPalette.EspressoPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            vm.soundPlayer.playPaperClick()
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                camLauncher.launch(vm.prepareCameraCapture(context, target = "AVATAR"))
                            } else {
                                camPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(50)
                    ) { Text("Camera Photo", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { vm.soundPlayer.playPaperClick(); galleryPicker.launch("image/*") },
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Male", "Female", "Non-Binary", "Prefer not to say").forEach { opt ->
                    FilterChip(
                        selected = gender.equals(opt, ignoreCase = true),
                        onClick = { vm.soundPlayer.playPaperClick(); gender = opt },
                        label = { Text(opt, fontSize = 11.sp) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio / About You") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            validationError?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Button(
                onClick = {
                    val digits = phone.filter { it.isDigit() }
                    when {
                        name.isBlank() -> validationError = "Please enter your full name."
                        digits.length < 7 -> validationError = "Please enter a valid mobile number."
                        dob.isBlank() -> validationError = "Please enter or pick your date of birth."
                        gender.isBlank() -> validationError = "Please select your gender."
                        else -> {
                            validationError = null
                            vm.completeProfileOnboarding(name, bio, phone, dob, gender)
                        }
                    }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Save Profile & Continue") }
        }
    }
}

@Composable
fun VaultSetupScreen(vm: JournalViewModel) {
    var passphrase by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(AppLockType.PIN) }
    var pinCode by remember { mutableStateOf("") }
    var passwordCode by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusReq = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (vm.autoKeyboardEnabled) {
            focusReq.requestFocus()
            keyboard?.show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_key),
                    contentDescription = "Vault Key",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Text("Zero-Knowledge Vault", style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Choose your preferred app lock type (PIN, Password, or No Passcode). You can change or remove it anytime in App Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedType == AppLockType.PIN,
                    onClick = { vm.soundPlayer.playPaperClick(); selectedType = AppLockType.PIN },
                    label = { Text("PIN", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = selectedType == AppLockType.PASSWORD,
                    onClick = { vm.soundPlayer.playPaperClick(); selectedType = AppLockType.PASSWORD },
                    label = { Text("Password", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = selectedType == AppLockType.NONE,
                    onClick = { vm.soundPlayer.playPaperClick(); selectedType = AppLockType.NONE },
                    label = { Text("No Lock", fontSize = 12.sp) }
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Vault Master Passphrase (Optional)") },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(focusReq)
            )
            Spacer(Modifier.height(10.dp))
            when (selectedType) {
                AppLockType.PIN -> {
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { if (it.length <= 4) pinCode = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Set 4-Digit Unlock PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AppLockType.PASSWORD -> {
                    OutlinedTextField(
                        value = passwordCode,
                        onValueChange = { passwordCode = it },
                        label = { Text("Custom App Password (min 4 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AppLockType.NONE -> {
                    Text(
                        "App opens directly without asking for a PIN or password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    vm.setupVaultWithPassphrase(
                        passphrase = passphrase.ifBlank { "cozy-vault-key" },
                        customPin = pinCode.ifBlank { "2580" },
                        initialLockType = selectedType,
                        customPassword = passwordCode
                    )
                },
                enabled = when (selectedType) {
                    AppLockType.PIN -> pinCode.length == 4
                    AppLockType.PASSWORD -> passwordCode.length >= 4
                    AppLockType.NONE -> true
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Create Encrypted Vault & Enter") }
        }
    }
}

@Composable
fun LockScreen(vm: JournalViewModel, onBiometricRequest: () -> Unit) {
    if (vm.lockType == AppLockType.NONE) {
        LaunchedEffect(Unit) { vm.gate = AppGate.MAIN }
        return
    }

    var pin by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun triggerWrongShake(msg: String) {
        vm.soundPlayer.playVaultLock()
        pinError = msg
        scope.launch {
            listOf(-22f, 22f, -14f, 14f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    fun pushDigit(digit: String) {
        if (pin.length >= 4) return
        vm.soundPlayer.playPaperClick()
        pinError = null
        val updated = pin + digit
        pin = updated
        if (updated.length == 4) {
            if (vm.verifyPasscode(updated)) {
                vm.soundPlayer.playVaultUnlock()
                vm.gate = AppGate.MAIN
            } else {
                pin = ""
                triggerWrongShake("Incorrect PIN. Try again.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(68.dp),
            shape = CircleShape,
            color = if (vm.darkTheme) CozyPalette.MidnightSurface else Color.White.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f)),
            shadowElevation = 4.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Journal Locked", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            if (vm.lockType == AppLockType.PASSWORD) "SQLCipher AES-256 • Password Protected"
            else "SQLCipher AES-256 • Biometric & PIN Protected",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(22.dp))

        if (vm.lockType == AppLockType.PASSWORD) {
            LiquidGlassCard(
                darkTheme = vm.darkTheme,
                modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = shakeOffset.value }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it; pinError = null },
                        label = { Text("Enter App Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (vm.verifyPasscode(passwordInput)) {
                                    vm.soundPlayer.playVaultUnlock()
                                    vm.gate = AppGate.MAIN
                                } else {
                                    passwordInput = ""
                                    triggerWrongShake("Incorrect password. Try again.")
                                }
                            },
                            enabled = passwordInput.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Unlock Journal") }
                        OutlinedButton(
                            onClick = onBiometricRequest,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_biometric),
                                contentDescription = "Unlock with Biometric",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // 4 PIN Dots with spring pop + wrong-PIN horizontal shake
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.graphicsLayer { translationX = shakeOffset.value }
            ) {
                repeat(4) { idx ->
                    val filled = idx < pin.length
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "pinDotScale$idx"
                    )
                    Surface(
                        modifier = Modifier.size(16.dp).scale(dotScale),
                        shape = CircleShape,
                        color = if (filled) MaterialTheme.colorScheme.primary else Color.Transparent,
                        border = BorderStroke(
                            1.5.dp,
                            if (filled) MaterialTheme.colorScheme.primary else CozyPalette.OutlineSoft
                        )
                    ) {}
                }
            }

            pinError?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(28.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                rows.forEach { rowDigits ->
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        rowDigits.forEach { d ->
                            KeypadCircleButton(darkTheme = vm.darkTheme, onClick = { pushDigit(d) }) {
                                Text(
                                    text = d,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }

                // Bottom Row: Biometric | 0 | Backspace
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    KeypadCircleButton(darkTheme = vm.darkTheme, onClick = onBiometricRequest) {
                        Icon(
                            painter = painterResource(R.drawable.ic_biometric),
                            contentDescription = "Unlock with Biometric",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    KeypadCircleButton(darkTheme = vm.darkTheme, onClick = { pushDigit("0") }) {
                        Text(
                            text = "0",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    KeypadCircleButton(
                        darkTheme = vm.darkTheme,
                        onClick = {
                            vm.soundPlayer.playPaperClick()
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_backspace),
                            contentDescription = "Backspace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadCircleButton(
    darkTheme: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "keyPressScale"
    )
    Surface(
        modifier = Modifier
            .size(72.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = CircleShape,
        color = if (darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.45f)),
        shadowElevation = if (darkTheme) 2.dp else 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
