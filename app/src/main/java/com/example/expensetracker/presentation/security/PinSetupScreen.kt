package com.example.expensetracker.presentation.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Password
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.security.PinCheck
import com.example.expensetracker.data.security.PinRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PinFlow(val title: String) {
    SET("PIN kilidini qur"),
    CHANGE("PIN-i dəyiş"),
    DISABLE("PIN kilidini söndür")
}

private enum class PinStep { CURRENT, NEW, CONFIRM }

@HiltViewModel
class PinSetupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appLock: AppLock
) : ViewModel() {

    val flow: PinFlow = runCatching { PinFlow.valueOf(savedStateHandle.get<String>("mode")!!) }.getOrDefault(PinFlow.SET)

    private var step by mutableStateOf(if (flow == PinFlow.SET) PinStep.NEW else PinStep.CURRENT)
    private var firstPin: String? = null
    private var busy = false

    var entered by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var isError by mutableStateOf(false)
        private set

    private val _done = Channel<String>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    val prompt: String
        get() = when (step) {
            PinStep.CURRENT -> "Hazırkı PIN-i daxil edin"
            PinStep.NEW -> "Yeni ${PinRules.LENGTH} rəqəmli PIN seçin"
            PinStep.CONFIRM -> "Yeni PIN-i təkrar daxil edin"
        }

    fun digit(d: Char) {
        if (busy || entered.length >= PinRules.LENGTH) return
        entered += d
        if (entered.length == 1) {
            message = null
            isError = false
        }
        if (entered.length == PinRules.LENGTH) complete(entered)
    }

    fun backspace() {
        if (!busy) entered = entered.dropLast(1)
    }

    fun clear() {
        if (!busy) entered = ""
    }

    private fun error(text: String) {
        message = text
        isError = true
        entered = ""
    }

    private fun complete(pin: String) {
        when (step) {
            PinStep.CURRENT -> {
                busy = true
                viewModelScope.launch {
                    when (val result = appLock.checkPin(pin)) {
                        PinCheck.Correct -> {
                            entered = ""
                            if (flow == PinFlow.DISABLE) {
                                appLock.disable()
                                _done.send("PIN kilidi söndürüldü")
                            } else {
                                step = PinStep.NEW
                            }
                        }
                        is PinCheck.Wrong -> error("Yanlış PIN. ${result.attemptsLeft} cəhd qalıb")
                        is PinCheck.LockedOut -> error("Çox səhv cəhd. Bir az sonra yenidən yoxlayın")
                    }
                    busy = false
                }
            }
            PinStep.NEW -> {
                val weakness = PinRules.weaknessOf(pin)
                if (weakness != null) {
                    error(weakness)
                } else {
                    firstPin = pin
                    entered = ""
                    step = PinStep.CONFIRM
                }
            }
            PinStep.CONFIRM -> {
                if (pin != firstPin) {
                    firstPin = null
                    step = PinStep.NEW
                    error("PIN-lər üst-üstə düşmədi. Yenidən seçin")
                    return
                }
                busy = true
                viewModelScope.launch {
                    appLock.setPin(pin)
                    entered = ""
                    _done.send(if (flow == PinFlow.SET) "PIN kilidi aktivdir" else "PIN dəyişdirildi")
                    busy = false
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinSetupScreen(
    onBack: () -> Unit,
    onDone: (String) -> Unit,
    viewModel: PinSetupViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) { viewModel.done.collect(onDone) }
    val icon = when (viewModel.flow) {
        PinFlow.SET -> Icons.Filled.Password
        PinFlow.CHANGE -> Icons.Filled.LockReset
        PinFlow.DISABLE -> Icons.Filled.LockOpen
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(viewModel.flow.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(16.dp))
            PinHeader(icon, viewModel.prompt, subtitleFor(viewModel.flow))
            Spacer(Modifier.height(28.dp))
            PinDots(viewModel.entered.length, isError = viewModel.isError)
            PinMessage(viewModel.message, viewModel.isError)
            Spacer(Modifier.height(8.dp))
            PinKeypad(
                enabled = true,
                onDigit = viewModel::digit,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clear
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun subtitleFor(flow: PinFlow) = when (flow) {
    PinFlow.SET -> "Tətbiq açılanda və bir müddət istifadə olunmayanda bu PIN soruşulacaq"
    PinFlow.CHANGE -> "Əvvəlcə hazırkı PIN-i təsdiqləyin"
    PinFlow.DISABLE -> "Kilidi söndürmək üçün hazırkı PIN-i təsdiqləyin"
}
