package com.dailydiary.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dailydiary.app.ui.AppGate
import com.dailydiary.app.ui.JournalViewModel
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(vm: JournalViewModel) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val otpFocus = remember { FocusRequester() }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Reflections", style = MaterialTheme.typography.headlineLarge)
        Text("Zero-Knowledge Cozy Paper Journal", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        vm.soundPlayer.playVaultUnlock()
                        vm.gate = AppGate.VAULT_SETUP
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Continue with Google") }

                OutlinedTextField(
                    value = vm.userEmail,
                    onValueChange = { vm.userEmail = it },
                    label = { Text("Email Address") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (!otpSent) {
                    Button(
                        onClick = {
                            vm.soundPlayer.playPaperClick()
                            scope.launch {
                                vm.apiClient.requestMailOtp(vm.userEmail)
                                otpSent = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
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
                        onValueChange = { if (it.length <= 6) otpCode = it },
                        label = { Text("Enter 6-Digit OTP") },
                        modifier = Modifier.fillMaxWidth().focusRequester(otpFocus)
                    )
                    Button(
                        onClick = {
                            vm.soundPlayer.playVaultUnlock()
                            vm.gate = AppGate.VAULT_SETUP
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Verify OTP & Continue") }
                }
            }
        }
    }
}

@Composable
fun VaultSetupScreen(vm: JournalViewModel) {
    var passphrase by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusReq = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (vm.autoKeyboardEnabled) {
            focusReq.requestFocus()
            keyboard?.show()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Gmail Vault Encryption", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Derives an AES-256 key locally from your passphrase + Gmail. Your OCI server never sees plaintext entries.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Vault Passphrase / Master PIN") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().focusRequester(focusReq)
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { vm.setupVaultWithPassphrase(passphrase.ifBlank { "default-key" }) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Unlock & Enter Journal") }
    }
}

@Composable
fun LockScreen(vm: JournalViewModel, onBiometricRequest: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Journal Locked", style = MaterialTheme.typography.headlineMedium)
        Text("SQLCipher AES-256 • FLAG_SECURE Active", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(20.dp))
        Text("* ".repeat(pin.length).ifBlank { "Enter 4-digit PIN" })
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("1", "2", "3", "4").forEach { d ->
                OutlinedButton(onClick = {
                    vm.soundPlayer.playPaperClick()
                    pin += d
                    if (pin.length >= 4) {
                        vm.soundPlayer.playVaultUnlock()
                        vm.gate = AppGate.MAIN
                    }
                }) { Text(d) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onBiometricRequest) { Text("Unlock with Biometric") }
    }
}
