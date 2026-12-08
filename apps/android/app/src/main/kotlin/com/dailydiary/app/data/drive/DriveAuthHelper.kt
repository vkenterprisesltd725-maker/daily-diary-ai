package com.dailydiary.app.data.drive

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.dailydiary.app.ui.JournalViewModel
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

@Composable
fun rememberGoogleDriveAuthTrigger(vm: JournalViewModel): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            runCatching {
                val authResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(res.data)
                vm.onDriveAuthorized(context, authResult.accessToken)
            }.onFailure { err ->
                vm.statusMessage = "Google Drive access failed: ${err.localizedMessage ?: "Retry"}"
            }
        } else {
            vm.statusMessage = "Google Drive permission was cancelled"
        }
    }

    return {
        vm.soundPlayer.playPaperClick()
        requestDriveScope(context, vm) { pendingRequest ->
            launcher.launch(pendingRequest)
        }
    }
}

private fun requestDriveScope(
    context: Context,
    vm: JournalViewModel,
    onNeedsConsent: (IntentSenderRequest) -> Unit
) {
    val req = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
        .build()

    Identity.getAuthorizationClient(context)
        .authorize(req)
        .addOnSuccessListener { result ->
            val pendingIntent = result.pendingIntent
            if (result.hasResolution() && pendingIntent != null) {
                onNeedsConsent(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
            } else {
                vm.onDriveAuthorized(context, result.accessToken)
            }
        }
        .addOnFailureListener { err ->
            vm.statusMessage = "Could not request Google Drive access: ${err.localizedMessage ?: err.javaClass.simpleName}"
        }
}
