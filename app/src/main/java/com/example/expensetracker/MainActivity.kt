package com.example.expensetracker

import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.settings.SettingsRepository
import com.example.expensetracker.data.settings.ThemeMode
import com.example.expensetracker.presentation.navigation.ZenithApp
import com.example.expensetracker.presentation.security.LockScreen
import com.example.expensetracker.ui.theme.ExpenseTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A FragmentActivity because the fingerprint prompt (androidx.biometric) needs one. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    lateinit var appLock: AppLock

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // With the lock on, the "recent apps" preview must not show balances (Android 13+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            lifecycleScope.launch {
                appLock.state.map { it.enabled }.distinctUntilChanged().collect { enabled ->
                    setRecentsScreenshotEnabled(!enabled)
                }
            }
        }

        setContent {
            val mode by settings.themeMode.collectAsState()
            val lock by appLock.state.collectAsState()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ExpenseTrackerTheme(darkTheme = dark) {
                // While locked the app is not composed at all (nothing behind the lock, no open
                // dialogs on top of it); its navigation and screen state are kept by the holder
                // and come back exactly as they were after unlocking.
                val holder = rememberSaveableStateHolder()
                if (lock.locked) {
                    LockScreen()
                } else {
                    holder.SaveableStateProvider("app") { ZenithApp() }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        // A rotation also stops the activity; that is not "leaving the app".
        if (!isChangingConfigurations) appLock.onAppBackgrounded()
    }
}
