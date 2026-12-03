package com.example.expensetracker.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.backup.BackupSerializer
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.security.LockState
import com.example.expensetracker.data.security.PinCheck
import com.example.expensetracker.data.security.RelockAfter
import com.example.expensetracker.data.settings.SettingsRepository
import com.example.expensetracker.data.settings.ThemeMode
import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class DataStats(val transactions: Int = 0, val categories: Int = 0)

/** The "reset everything" dialog. [pinRequired] when the app lock is on. */
data class ResetDialogState(
    val pinRequired: Boolean,
    val busy: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: FinanceRepository,
    private val settings: SettingsRepository,
    private val appLock: AppLock
) : ViewModel() {

    val lockState: StateFlow<LockState> = appLock.state

    fun setBiometricEnabled(enabled: Boolean) = appLock.setBiometricEnabled(enabled)

    fun setRelockAfter(value: RelockAfter) = appLock.setRelockAfter(value)

    val themeMode: StateFlow<ThemeMode> = settings.themeMode

    val stats: StateFlow<DataStats> = combine(repository.transactions, repository.categories) { t, c ->
        DataStats(t.size, c.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DataStats())

    /** A parsed backup waiting for the user to confirm the restore. */
    private val _pendingRestore = MutableStateFlow<BackupSnapshot?>(null)
    val pendingRestore: StateFlow<BackupSnapshot?> = _pendingRestore.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun setTheme(mode: ThemeMode) = settings.setThemeMode(mode)

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val txs = repository.transactions.first()
                val csv = BackupSerializer.toCsv(txs)
                write(uri, csv)
                txs.size
            }
                .onSuccess { _messages.send("$it əməliyyat CSV faylına yazıldı") }
                .onFailure { _messages.send("İxrac alınmadı: ${it.message}") }
        }
    }

    fun backup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val snapshot = repository.exportSnapshot()
                write(uri, BackupSerializer.toJson(snapshot, System.currentTimeMillis()))
                snapshot.transactions.size
            }
                .onSuccess { _messages.send("Ehtiyat nüsxə yaradıldı ($it əməliyyat)") }
                .onFailure { _messages.send("Ehtiyat nüsxə alınmadı: ${it.message}") }
        }
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Fayl açılmadı")
                }
                withContext(Dispatchers.Default) { BackupSerializer.fromJson(text) }
            }
                .onSuccess { _pendingRestore.value = it }
                .onFailure { _messages.send(it.message ?: "Fayl oxunmadı") }
        }
    }

    fun confirmRestore() {
        val snapshot = _pendingRestore.value ?: return
        _pendingRestore.value = null
        viewModelScope.launch {
            runCatching { repository.importSnapshot(snapshot) }
                .onSuccess { _messages.send("Bərpa olundu: ${snapshot.transactions.size} əməliyyat, ${snapshot.categories.size} kateqoriya") }
                .onFailure { _messages.send("Bərpa alınmadı: ${it.message}") }
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    // ---------- Reset everything ----------

    private val _reset = MutableStateFlow<ResetDialogState?>(null)
    val reset: StateFlow<ResetDialogState?> = _reset.asStateFlow()

    fun openReset() {
        _reset.value = ResetDialogState(pinRequired = appLock.state.value.enabled)
    }

    fun dismissReset() {
        if (_reset.value?.busy != true) _reset.value = null
    }

    fun confirmReset(pin: String, alsoSettings: Boolean) {
        val dialog = _reset.value ?: return
        if (dialog.busy) return
        _reset.value = dialog.copy(busy = true, error = null)
        viewModelScope.launch {
            if (dialog.pinRequired) {
                // Same counter as the lock screen, so this cannot be used to guess the PIN.
                val error = when (val check = appLock.checkPin(pin)) {
                    PinCheck.Correct -> null
                    is PinCheck.Wrong -> "Yanlış PIN. ${check.attemptsLeft} cəhd qalıb"
                    is PinCheck.LockedOut -> "Çox səhv cəhd. Bir az sonra yenidən yoxlayın"
                }
                if (error != null) {
                    _reset.value = dialog.copy(busy = false, error = error)
                    return@launch
                }
            }
            runCatching { repository.resetAll() }
                .onSuccess {
                    if (alsoSettings) {
                        settings.setThemeMode(ThemeMode.SYSTEM)
                        appLock.disable()
                        appLock.setRelockAfter(RelockAfter.ONE_MINUTE)
                    }
                    _reset.value = null
                    _messages.send(if (alsoSettings) "Tətbiq tam sıfırlandı" else "Bütün məlumatlar silindi")
                }
                .onFailure { _reset.value = dialog.copy(busy = false, error = "Sıfırlamaq alınmadı: ${it.message}") }
        }
    }

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Fayl yaradılmadı")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
