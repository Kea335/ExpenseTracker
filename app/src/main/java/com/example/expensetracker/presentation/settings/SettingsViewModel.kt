package com.example.expensetracker.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.backup.BackupSerializer
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.security.LockState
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

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Fayl yaradılmadı")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
