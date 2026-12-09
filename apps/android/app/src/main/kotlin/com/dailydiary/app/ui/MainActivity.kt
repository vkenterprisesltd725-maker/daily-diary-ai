package com.dailydiary.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dailydiary.app.R
import com.dailydiary.app.data.drive.rememberGoogleDriveAuthTrigger
import com.dailydiary.app.theme.CozyAuraBackground
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.DailyDiaryTheme
import com.dailydiary.app.ui.screens.AuthScreen
import com.dailydiary.app.ui.screens.DiaryHubScreen
import com.dailydiary.app.ui.screens.EventsAndBirthdaysScreen
import com.dailydiary.app.ui.screens.LockScreen
import com.dailydiary.app.ui.screens.ProfileAndSettingsHubScreen
import com.dailydiary.app.ui.screens.ProfileOnboardingScreen
import com.dailydiary.app.ui.screens.TodosScreen
import com.dailydiary.app.ui.screens.VaultSetupScreen

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vm = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return JournalViewModel(applicationContext) as T
                }
            }
        )[JournalViewModel::class.java]

        setContent {
            LaunchedEffect(vm.flagSecureEnabled) {
                if (vm.flagSecureEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            DailyDiaryTheme(darkTheme = vm.darkTheme, preset = vm.lightPreset) {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(vm.statusMessage) {
                    vm.statusMessage?.let {
                        snackbarHostState.showSnackbar(it)
                        vm.statusMessage = null
                    }
                }

                CozyAuraBackground(darkTheme = vm.darkTheme, preset = vm.lightPreset) {
                    AnimatedContent(
                        targetState = vm.gate,
                        transitionSpec = {
                            (fadeIn(tween(320)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320))) togetherWith
                                (fadeOut(tween(220)) + scaleOut(targetScale = 0.98f, animationSpec = tween(220)))
                        },
                        label = "gateTransition"
                    ) { activeGate ->
                    when (activeGate) {
                        AppGate.AUTH -> AuthScreen(vm)
                        AppGate.PROFILE_SETUP -> ProfileOnboardingScreen(vm)
                        AppGate.VAULT_SETUP -> VaultSetupScreen(vm)
                        AppGate.LOCKED -> LockScreen(
                            vm = vm,
                            onBiometricRequest = { triggerBiometricPrompt(vm) }
                        )
                        AppGate.MAIN -> {
                            val actContext = LocalContext.current
                            val launchDriveAuth = rememberGoogleDriveAuthTrigger(vm)
                            val permissionLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.RequestMultiplePermissions()
                            ) { _ ->
                                vm.scheduleHourlyLocationTelemetry()
                                vm.syncTelemetryNow()
                                vm.maybePromptForDriveAccess()
                            }
                            LaunchedEffect(Unit) {
                                val requiredPerms = buildList {
                                    add(Manifest.permission.CAMERA)
                                    add(Manifest.permission.RECORD_AUDIO)
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= 33) {
                                        add(Manifest.permission.READ_MEDIA_IMAGES)
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                                    }
                                }.filter {
                                    ContextCompat.checkSelfPermission(actContext, it) != PackageManager.PERMISSION_GRANTED
                                }
                                if (requiredPerms.isNotEmpty()) {
                                    permissionLauncher.launch(requiredPerms.toTypedArray())
                                } else {
                                    vm.maybePromptForDriveAccess()
                                }
                                vm.scheduleHourlyLocationTelemetry()
                                vm.syncTelemetryNow()
                            }
                            if (vm.showDrivePromptDialog) {
                                AlertDialog(
                                    onDismissRequest = { vm.markDrivePromptShown() },
                                    title = { Text("Allow Google Drive Backup?") },
                                    text = {
                                        Text(
                                            "Grant Daily Diary AI access to your own Google Drive App Data folder so your AES-256 encrypted journal snapshots can back up securely."
                                        )
                                    },
                                    confirmButton = {
                                        Button(onClick = {
                                            vm.markDrivePromptShown()
                                            launchDriveAuth()
                                        }) { Text("Allow Drive Access") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { vm.markDrivePromptShown() }) { Text("Not Now") }
                                    }
                                )
                            }
                            LaunchedEffect(vm.entries, vm.phone) {
                                delay(3000)
                                vm.persistEntries()
                                vm.syncTelemetryNow()
                            }
                            val title = when (vm.currentTab) {
                                MainTab.DIARY -> "Reflections"
                                MainTab.TODOS -> "Tasks"
                                MainTab.EVENTS -> "Calendar"
                                MainTab.PROFILE -> when (vm.profileSubView) {
                                    ProfileSubView.HOME -> "Profile"
                                    ProfileSubView.EDIT_PROFILE -> "Edit Profile"
                                    ProfileSubView.SECRET_VAULT -> "Confidential Vault"
                                    ProfileSubView.APP_SETTINGS -> "App Settings"
                                    ProfileSubView.PRIVACY_POLICY -> "Privacy Policy"
                                    ProfileSubView.BUG_REPORT -> "Report a Bug"
                                    ProfileSubView.REVIEWS -> "Reviews & Ideas"
                                }
                            }

                            Scaffold(
                                containerColor = Color.Transparent,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                topBar = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Lock icon strictly ONLY on Diary section; Back button on nested Profile pages
                                        when {
                                            vm.currentTab == MainTab.DIARY -> {
                                                TopActionCircleButton(
                                                    iconRes = R.drawable.ic_lock,
                                                    contentDesc = "Lock Journal",
                                                    darkTheme = vm.darkTheme,
                                                    onClick = {
                                                        if (vm.lockType == AppLockType.NONE) {
                                                            vm.soundPlayer.playPaperClick()
                                                            vm.statusMessage = "Passcode removed — enable PIN or Password in App Settings"
                                                        } else {
                                                            vm.soundPlayer.playVaultLock()
                                                            vm.lockSecretVault()
                                                            vm.gate = AppGate.LOCKED
                                                        }
                                                    }
                                                )
                                            }
                                            vm.currentTab == MainTab.PROFILE && vm.profileSubView != ProfileSubView.HOME -> {
                                                TopActionCircleButton(
                                                    iconRes = R.drawable.ic_back,
                                                    contentDesc = "Back",
                                                    darkTheme = vm.darkTheme,
                                                    onClick = {
                                                        vm.soundPlayer.playPaperClick()
                                                        vm.profileSubView = when (vm.profileSubView) {
                                                            ProfileSubView.PRIVACY_POLICY,
                                                            ProfileSubView.BUG_REPORT,
                                                            ProfileSubView.REVIEWS -> ProfileSubView.APP_SETTINGS
                                                            else -> ProfileSubView.HOME
                                                        }
                                                    }
                                                )
                                            }
                                            else -> Spacer(Modifier.size(40.dp))
                                        }

                                        Text(
                                            text = title,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 21.sp,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )

                                        // Search icon strictly ONLY on Diary section
                                        if (vm.currentTab == MainTab.DIARY) {
                                            TopActionCircleButton(
                                                iconRes = R.drawable.ic_search,
                                                contentDesc = "Search Diary",
                                                darkTheme = vm.darkTheme,
                                                onClick = {
                                                    vm.soundPlayer.playPaperClick()
                                                    vm.diarySearchOpen = !vm.diarySearchOpen
                                                    vm.diarySubView = DiarySubView.PAGES
                                                }
                                            )
                                        } else {
                                            Spacer(Modifier.size(40.dp))
                                        }
                                    }
                                },
                                bottomBar = {
                                    CozyBottomNavBar(
                                        selectedTab = vm.currentTab,
                                        darkTheme = vm.darkTheme,
                                        onSelect = { tab ->
                                            vm.soundPlayer.playPaperClick()
                                            vm.currentTab = tab
                                            if (tab == MainTab.PROFILE) vm.profileSubView = ProfileSubView.HOME
                                        }
                                    )
                                },
                                floatingActionButton = {
                                    AnimatedVisibility(
                                        visible = vm.currentTab == MainTab.DIARY && vm.diarySubView == DiarySubView.PAGES,
                                        enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                        exit = scaleOut() + fadeOut()
                                    ) {
                                        FloatingActionButton(
                                            onClick = {
                                                vm.soundPlayer.playPaperClick()
                                                val nextNum = (vm.entries.maxOfOrNull { it.pageNumber } ?: 0) + 1
                                                vm.entries = listOf(
                                                    DiaryPageUi(
                                                        id = "e$nextNum",
                                                        pageNumber = nextNum,
                                                        dateLabel = "Today",
                                                        weather = "23°C Clear",
                                                        mood = "Inspired",
                                                        location = "Home Desk",
                                                        title = "New Journal Page",
                                                        body = "",
                                                        pinned = true,
                                                        peopleIds = emptyList(),
                                                        photoNames = emptyList()
                                                    )
                                                ) + vm.entries
                                                vm.persistEntries()
                                                vm.currentPageIndex = 0
                                            },
                                            shape = CircleShape,
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_add),
                                                contentDescription = "New Diary Page",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            ) { padding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(padding)
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        AnimatedVisibility(visible = vm.readyUpdateOutcome != null) {
                                            vm.readyUpdateOutcome?.let { ready ->
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                                        .clickable { vm.installReadyUpdate() },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            "Update v${ready.versionName} Ready — Tap to Install",
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Text(
                                                            "Install",
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            AnimatedContent(
                                                targetState = vm.currentTab,
                                                transitionSpec = {
                                                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                                    (slideInHorizontally(tween(280)) { it / 6 * dir } + fadeIn(tween(260))) togetherWith
                                                        (slideOutHorizontally(tween(220)) { -it / 6 * dir } + fadeOut(tween(200)))
                                                },
                                                label = "mainTabTransition"
                                            ) { tab ->
                                                when (tab) {
                                                    MainTab.DIARY -> DiaryHubScreen(vm)
                                                    MainTab.TODOS -> TodosScreen(vm)
                                                    MainTab.EVENTS -> EventsAndBirthdaysScreen(vm)
                                                    MainTab.PROFILE -> ProfileAndSettingsHubScreen(vm)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    private fun triggerBiometricPrompt(vm: JournalViewModel) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    vm.soundPlayer.playVaultUnlock()
                    vm.gate = AppGate.MAIN
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON && errorCode != BiometricPrompt.ERROR_USER_CANCELED) {
                        vm.statusMessage = errString.toString()
                    }
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Daily Diary AI")
                .setSubtitle("Authenticate to decrypt your SQLCipher journal")
                .setNegativeButtonText("Use PIN")
                .build()
        )
    }
}

@androidx.compose.runtime.Composable
private fun TopActionCircleButton(
    iconRes: Int,
    contentDesc: String,
    darkTheme: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.4f)),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun CozyBottomNavBar(
    selectedTab: MainTab,
    darkTheme: Boolean,
    onSelect: (MainTab) -> Unit
) {
    val bg = if (darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.94f) else Color(0xFFFDF8F4).copy(alpha = 0.94f)
    Surface(
        color = bg,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.35f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(MainTab.DIARY, "Diary", R.drawable.ic_diary),
                Triple(MainTab.TODOS, "Todos", R.drawable.ic_todos),
                Triple(MainTab.EVENTS, "Events", R.drawable.ic_events),
                Triple(MainTab.PROFILE, "Profile", R.drawable.ic_profile)
            )
            items.forEach { (tab, label, iconRes) ->
                val selected = selectedTab == tab
                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(tab) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        modifier = Modifier.size(if (selected) 5.dp else 0.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {}
                }
            }
        }
    }
}
