package com.example.expensetracker.presentation.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.security.PinCheck
import com.example.expensetracker.data.security.PinRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LockViewModel @Inject constructor(private val appLock: AppLock) : ViewModel() {

    val state = appLock.state

    var entered by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
    var isError by mutableStateOf(false)
        private set
    private var checking = false

    fun digit(d: Char) {
        if (checking || entered.length >= PinRules.LENGTH || isLockedOut()) return
        entered += d
        message = null
        isError = false
        if (entered.length == PinRules.LENGTH) submit()
    }

    fun backspace() {
        if (!checking) entered = entered.dropLast(1)
    }

    fun clear() {
        if (!checking) entered = ""
    }

    fun biometricSucceeded() {
        entered = ""
        message = null
        appLock.unlockWithBiometric()
    }

    fun showError(text: String) {
        message = text
        isError = true
    }

    private fun isLockedOut() = state.value.lockoutUntil > System.currentTimeMillis()

    private fun submit() {
        checking = true
        val pin = entered
        viewModelScope.launch {
            when (val result = appLock.unlockWithPin(pin)) {
                PinCheck.Correct -> message = null
                is PinCheck.Wrong -> showError(
                    if (result.attemptsLeft <= 3) "Yanlış PIN. ${result.attemptsLeft} cəhd qalıb" else "Yanlış PIN"
                )
                is PinCheck.LockedOut -> message = null // the countdown takes over
            }
            entered = ""
            checking = false
        }
    }
}

/** Full-screen lock. The app's content is not composed at all while this is shown. */
@Composable
fun LockScreen(viewModel: LockViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val availability = remember(context) { Biometrics.availability(context) }
    val canUseBiometric = state.biometricEnabled && activity != null && availability == BiometricAvailability.AVAILABLE
    var showForgot by remember { mutableStateOf(false) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lockedOut = state.lockoutUntil > now
    LaunchedEffect(state.lockoutUntil) {
        now = System.currentTimeMillis()
        while (state.lockoutUntil > now) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

    fun askBiometric() {
        if (activity == null) return
        Biometrics.prompt(
            activity = activity,
            title = "Zenith-i açın",
            negativeText = "PIN ilə daxil ol",
            onSuccess = viewModel::biometricSucceeded,
            onError = viewModel::showError
        )
    }

    // Offer the fingerprint once each time the lock appears, after the activity is resumed.
    LaunchedEffect(Unit) {
        if (canUseBiometric) {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            askBiometric()
        }
    }

    BackHandler { activity?.moveTaskToBack(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(24.dp))
        PinHeader(Icons.Filled.Lock, "Zenith", "Davam etmək üçün PIN kodu daxil edin")
        Spacer(Modifier.height(28.dp))
        PinDots(count = viewModel.entered.length, isError = viewModel.isError)
        val lockoutText = if (lockedOut) {
            val seconds = ((state.lockoutUntil - now + 999) / 1000).toInt()
            "Çox səhv cəhd. ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')} sonra yenidən yoxlayın"
        } else {
            null
        }
        PinMessage(lockoutText ?: viewModel.message, isError = lockedOut || viewModel.isError)
        Spacer(Modifier.height(8.dp))
        PinKeypad(
            enabled = !lockedOut,
            onDigit = viewModel::digit,
            onBackspace = viewModel::backspace,
            onClear = viewModel::clear,
            extraKey = if (canUseBiometric) {
                { IconKey(Icons.Filled.Fingerprint, "Barmaq izi ilə aç", enabled = true, onClick = ::askBiometric) }
            } else {
                null
            }
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { showForgot = true }) { Text("PIN-i unutmusunuz?") }
    }

    if (showForgot) {
        AlertDialog(
            onDismissRequest = { showForgot = false },
            title = { Text("PIN bərpa olunmur") },
            text = {
                Text(
                    "Təhlükəsizlik üçün PIN heç yerdə açıq saxlanmır və bərpa edilə bilməz. " +
                        "Kilidi yalnız tətbiqin məlumatlarını silməklə götürmək olar " +
                        "(Ayarlar → Tətbiqlər → Zenith → Yaddaş → Məlumatları sil) — bu zaman bütün əməliyyatlar silinir. " +
                        "Ehtiyat nüsxəniz varsa, sonra ondan bərpa edə bilərsiniz."
                )
            },
            confirmButton = { TextButton(onClick = { showForgot = false }) { Text("Aydındır") } }
        )
    }
}
