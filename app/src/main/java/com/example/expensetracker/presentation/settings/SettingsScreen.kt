package com.example.expensetracker.presentation.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.expensetracker.BuildConfig
import com.example.expensetracker.data.security.LockState
import com.example.expensetracker.data.security.PinRules
import com.example.expensetracker.data.security.RelockAfter
import com.example.expensetracker.data.settings.ThemeMode
import com.example.expensetracker.presentation.security.BiometricAvailability
import com.example.expensetracker.presentation.security.Biometrics
import com.example.expensetracker.presentation.security.PinFlow
import com.example.expensetracker.presentation.security.findFragmentActivity
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onManageCategories: () -> Unit,
    onPinFlow: (PinFlow) -> Unit,
    resultMessage: String?,
    onResultShown: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val theme by viewModel.themeMode.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val pending by viewModel.pendingRestore.collectAsState()
    val lock by viewModel.lockState.collectAsState()
    val reset by viewModel.reset.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }

    // Re-check fingerprint support on every resume: the user may enroll one in system settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumes++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val biometric = remember(resumes) { Biometrics.availability(context) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(resultMessage) {
        if (resultMessage != null) {
            // Clearing the result changes this effect's key and cancels it, so the snackbar
            // runs in the screen's scope instead.
            scope.launch { snackbar.showSnackbar(resultMessage) }
            onResultShown()
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(viewModel::exportCsv)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::backup)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::readBackup)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsCard("Görünüş") {
                    Text("Tema", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        ThemeMode.values().forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = theme == mode,
                                onClick = { viewModel.setTheme(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.values().size)
                            ) { Text(mode.title) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            item {
                SecurityCard(
                    lock = lock,
                    biometric = biometric,
                    onPinFlow = onPinFlow,
                    onBiometricChange = { enable ->
                        if (!enable) {
                            viewModel.setBiometricEnabled(false)
                        } else if (activity != null) {
                            // Turn it on only after one successful scan, so it is known to work.
                            Biometrics.prompt(
                                activity = activity,
                                title = "Barmaq izini təsdiqləyin",
                                negativeText = "Ləğv et",
                                onSuccess = { viewModel.setBiometricEnabled(true) },
                                onError = { scope.launch { snackbar.showSnackbar(it) } }
                            )
                        }
                    },
                    onRelockChange = viewModel::setRelockAfter
                )
            }
            item {
                SettingsCard("Kateqoriyalar") {
                    SettingsRow(
                        icon = Icons.Filled.Category,
                        title = "Kateqoriyalar və büdcələr",
                        subtitle = "${stats.categories} kateqoriya · ad, rəng, ikon, aylıq limit",
                        onClick = onManageCategories
                    )
                }
            }
            item {
                val today = LocalDate.now()
                SettingsCard("Məlumatlar") {
                    Text(
                        "Cəmi ${stats.transactions} əməliyyat. Məlumatlar yalnız bu cihazda saxlanılır — vaxtaşırı ehtiyat nüsxə yaradın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    SettingsRow(
                        icon = Icons.Filled.Backup,
                        title = "Ehtiyat nüsxə yarat",
                        subtitle = "Bütün məlumatları JSON faylına yaz",
                        onClick = { backupLauncher.launch("zenith-ehtiyat-$today.json") }
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Filled.Restore,
                        title = "Ehtiyat nüsxədən bərpa et",
                        subtitle = "Cari məlumatlar fayldakılarla əvəz olunacaq",
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Filled.TableView,
                        title = "CSV-yə ixrac et",
                        subtitle = "Excel və Google Sheets üçün cədvəl",
                        onClick = { csvLauncher.launch("zenith-emeliyyatlar-$today.csv") }
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Filled.DeleteForever,
                        title = "Hamısını sıfırla",
                        subtitle = "Bütün əməliyyatları sil, kateqoriyaları ilkin vəziyyətə qaytar",
                        onClick = viewModel::openReset,
                        danger = true
                    )
                }
            }
            item {
                SettingsCard("Haqqında") {
                    SettingsRow(
                        icon = Icons.Filled.Info,
                        title = "Zenith ${BuildConfig.VERSION_NAME}",
                        subtitle = "Şəxsi maliyyə: gəlir, xərc, xəzinə, büdcə və hesabatlar",
                        onClick = null
                    )
                }
            }
        }
    }

    reset?.let { state ->
        ResetDialog(
            state = state,
            transactionCount = stats.transactions,
            onBackup = { backupLauncher.launch("zenith-ehtiyat-${LocalDate.now()}.json") },
            onConfirm = viewModel::confirmReset,
            onDismiss = viewModel::dismissReset
        )
    }

    pending?.let { snapshot ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            icon = { Icon(Icons.Filled.Restore, contentDescription = null) },
            title = { Text("Məlumatlar əvəz olunsun?") },
            text = {
                Text(
                    "Fayldan ${snapshot.transactions.size} əməliyyat və ${snapshot.categories.size} kateqoriya oxundu. " +
                        "Bu cihazdakı ${stats.transactions} əməliyyat silinib onlarla əvəz olunacaq."
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) { Text("Bərpa et", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelRestore) { Text("Ləğv et") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SecurityCard(
    lock: LockState,
    biometric: BiometricAvailability,
    onPinFlow: (PinFlow) -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onRelockChange: (RelockAfter) -> Unit
) {
    SettingsCard("Təhlükəsizlik") {
        SwitchRow(
            icon = Icons.Filled.Lock,
            title = "PIN kilidi",
            subtitle = if (lock.enabled) "Aktivdir — tətbiq açılanda PIN soruşulur" else "Tətbiqi 4 rəqəmli PIN ilə qoruyun",
            checked = lock.enabled,
            enabled = true,
            onCheckedChange = { onPinFlow(if (it) PinFlow.SET else PinFlow.DISABLE) }
        )
        if (lock.enabled) {
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(
                icon = Icons.Filled.LockReset,
                title = "PIN-i dəyiş",
                subtitle = "Əvvəlcə hazırkı PIN təsdiqlənir",
                onClick = { onPinFlow(PinFlow.CHANGE) }
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            val available = biometric == BiometricAvailability.AVAILABLE
            SwitchRow(
                icon = Icons.Filled.Fingerprint,
                title = "Barmaq izi ilə aç",
                subtitle = when (biometric) {
                    BiometricAvailability.AVAILABLE -> "PIN yerinə barmaq izi (və ya üz) ilə açın"
                    BiometricAvailability.NOT_ENROLLED -> "Əvvəlcə cihazın ayarlarında barmaq izi əlavə edin"
                    BiometricAvailability.OLD_ANDROID -> "Android 9 və daha yeni versiya lazımdır"
                    BiometricAvailability.UNSUPPORTED -> "Bu cihazda dəstəklənmir"
                },
                checked = lock.biometricEnabled && available,
                enabled = available,
                onCheckedChange = onBiometricChange
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Tətbiqdən çıxdıqdan sonra kilidlənsin:",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            )
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                RelockAfter.values().forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = lock.relockAfter == option,
                        onClick = { onRelockChange(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, RelockAfter.values().size)
                    ) { Text(option.title, maxLines = 1) }
                }
            }
        }
        Text(
            "PIN unudulsa bərpa olunmur — ehtiyat nüsxəni vaxtaşırı yeniləyin.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        ),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) }
    )
}

/**
 * Two safeguards before wiping: an explicit "I understand" tick, and the PIN when the app
 * lock is on. A backup can be made from inside the dialog.
 */
@Composable
private fun ResetDialog(
    state: ResetDialogState,
    transactionCount: Int,
    onBackup: () -> Unit,
    onConfirm: (pin: String, alsoSettings: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var understood by rememberSaveable { mutableStateOf(false) }
    var alsoSettings by rememberSaveable { mutableStateOf(false) }
    var pin by rememberSaveable { mutableStateOf("") }
    val canConfirm = understood && !state.busy && (!state.pinRequired || PinRules.isWellFormed(pin))
    // A rejected PIN is cleared so the next attempt starts from an empty field.
    LaunchedEffect(state.error) { if (state.error != null) pin = "" }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Hər şey sıfırlansın?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "$transactionCount əməliyyat silinəcək, kateqoriyalar və büdcələr ilkin vəziyyətə qayıdacaq. " +
                        "Bunu geri qaytarmaq olmaz."
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onBackup, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Əvvəlcə ehtiyat nüsxə yarat")
                }
                Spacer(Modifier.height(4.dp))
                CheckRow(
                    checked = alsoSettings,
                    onChange = { alsoSettings = it },
                    text = "Ayarları da sıfırla (tema, PIN kilidi)",
                    enabled = !state.busy
                )
                CheckRow(
                    checked = understood,
                    onChange = { understood = it },
                    text = "Başa düşürəm, silinən məlumatlar geri qaytarılmayacaq",
                    enabled = !state.busy
                )
                if (state.pinRequired) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { text -> pin = text.filter { it in '0'..'9' }.take(PinRules.LENGTH) },
                        label = { Text("Təsdiq üçün PIN kod") },
                        singleLine = true,
                        enabled = !state.busy,
                        isError = state.error != null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(state.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pin, alsoSettings) },
                enabled = canConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text(if (state.busy) "Silinir…" else "Sıfırla") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.busy) { Text("Ləğv et") } }
    )
}

@Composable
private fun CheckRow(checked: Boolean, onChange: (Boolean) -> Unit, text: String, enabled: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(top = 16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    danger: Boolean = false
) {
    val modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val accent = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    ListItem(
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        leadingContent = { Icon(icon, contentDescription = null, tint = accent) },
        headlineContent = { Text(title, color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified) },
        supportingContent = { Text(subtitle) },
        trailingContent = if (onClick != null) {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
        } else {
            null
        }
    )
}
