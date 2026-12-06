package com.dailydiary.app.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dailydiary.app.theme.DailyDiaryTheme
import com.dailydiary.app.ui.screens.AuthScreen
import com.dailydiary.app.ui.screens.DiaryHubScreen
import com.dailydiary.app.ui.screens.EventsAndBirthdaysScreen
import com.dailydiary.app.ui.screens.LockScreen
import com.dailydiary.app.ui.screens.ProfileAndSettingsHubScreen
import com.dailydiary.app.ui.screens.TodosScreen
import com.dailydiary.app.ui.screens.VaultSetupScreen

class MainActivity : FragmentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vm = JournalViewModel(applicationContext)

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

                when (vm.gate) {
                    AppGate.AUTH -> AuthScreen(vm)
                    AppGate.VAULT_SETUP -> VaultSetupScreen(vm)
                    AppGate.LOCKED -> LockScreen(
                        vm = vm,
                        onBiometricRequest = { triggerBiometricPrompt(vm) }
                    )
                    AppGate.MAIN -> {
                        val title = when (vm.currentTab) {
                            MainTab.DIARY -> "Reflections"
                            MainTab.TODOS -> "Tasks"
                            MainTab.EVENTS -> "Calendar"
                            MainTab.PROFILE -> when (vm.profileSubView) {
                                ProfileSubView.HOME -> "Profile"
                                ProfileSubView.EDIT_PROFILE -> "Edit Profile"
                                ProfileSubView.APP_SETTINGS -> "App Settings"
                                ProfileSubView.PRIVACY_POLICY -> "Privacy & Licenses"
                                ProfileSubView.BUG_REPORT -> "Report a Bug"
                                ProfileSubView.REVIEWS -> "Reviews & Ideas"
                            }
                        }

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                CenterAlignedTopAppBar(
                                    title = { Text(title) },
                                    navigationIcon = {
                                        // Lock button ONLY on Diary section
                                        if (vm.currentTab == MainTab.DIARY) {
                                            TextButton(onClick = {
                                                vm.soundPlayer.playVaultLock()
                                                vm.gate = AppGate.LOCKED
                                            }) { Text("Lock") }
                                        } else if (vm.currentTab == MainTab.PROFILE && vm.profileSubView != ProfileSubView.HOME) {
                                            TextButton(onClick = {
                                                vm.soundPlayer.playPaperClick()
                                                vm.profileSubView = when (vm.profileSubView) {
                                                    ProfileSubView.PRIVACY_POLICY,
                                                    ProfileSubView.BUG_REPORT,
                                                    ProfileSubView.REVIEWS -> ProfileSubView.APP_SETTINGS
                                                    else -> ProfileSubView.HOME
                                                }
                                            }) { Text("Back") }
                                        }
                                    },
                                    actions = {
                                        // Search button ONLY on Diary section
                                        if (vm.currentTab == MainTab.DIARY) {
                                            TextButton(onClick = {
                                                vm.soundPlayer.playPaperClick()
                                                vm.diarySearchOpen = !vm.diarySearchOpen
                                                vm.diarySubView = DiarySubView.PAGES
                                            }) { Text("Search") }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                NavigationBar {
                                    MainTab.entries.forEach { tab ->
                                        val label = when (tab) {
                                            MainTab.DIARY -> "Diary"
                                            MainTab.TODOS -> "Todos"
                                            MainTab.EVENTS -> "Events"
                                            MainTab.PROFILE -> "Profile"
                                        }
                                        NavigationBarItem(
                                            selected = vm.currentTab == tab,
                                            onClick = {
                                                vm.soundPlayer.playPaperClick()
                                                vm.currentTab = tab
                                                if (tab == MainTab.PROFILE) vm.profileSubView = ProfileSubView.HOME
                                            },
                                            icon = { Text(label.take(1)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            },
                            floatingActionButton = {
                                if (vm.currentTab == MainTab.DIARY && vm.diarySubView == DiarySubView.PAGES) {
                                    FloatingActionButton(onClick = {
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
                                        vm.currentPageIndex = 0
                                    }) {
                                        Row { Spacer(Modifier.width(4.dp)); Text("+"); Spacer(Modifier.width(4.dp)) }
                                    }
                                }
                            }
                        ) { padding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                            ) {
                                when (vm.currentTab) {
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
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Daily Diary AI")
                .setSubtitle("Authenticate to decrypt SQLCipher vault")
                .setNegativeButtonText("Use PIN")
                .build()
        )
    }
}
