package com.example.phoneautomations

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.BackupCodec
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.data.StarterTemplates
import com.example.phoneautomations.permissions.PermissionHelper
import com.example.phoneautomations.scheduler.AlarmScheduler
import com.example.phoneautomations.scheduler.GeofenceScheduler
import com.example.phoneautomations.scheduler.WifiWorkScheduler
import com.example.phoneautomations.ui.GalleryScreen
import com.example.phoneautomations.ui.LogScreen
import com.example.phoneautomations.ui.PermissionStatus
import com.example.phoneautomations.ui.PhoneAutomationsTheme
import com.example.phoneautomations.ui.RuleEditorScreen
import com.example.phoneautomations.ui.RulesScreen
import com.example.phoneautomations.ui.SettingsScreen
import com.example.phoneautomations.worker.RuleActionWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen(val label: String) {
    LIBRARY("Library"),
    GALLERY("Gallery"),
    LOG("Log"),
    SETTINGS("Settings"),
}

private data class AppUiState(
    val rules: List<AutomationRule> = emptyList(),
    val logs: List<RunLogEntity> = emptyList(),
)

class MainActivity : ComponentActivity() {

    private var pendingContactCallback: ((String) -> Unit)? = null
    private var pendingExportJson: String? = null
    private var onBackupResult: ((String) -> Unit)? = null
    private var onImportRulesReady: ((List<AutomationRule>) -> Unit)? = null

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission status refreshes on resume */ }

    private val pickContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idx >= 0) {
                    val number = cursor.getString(idx)?.trim().orEmpty()
                    if (number.isNotEmpty()) pendingContactCallback?.invoke(number)
                }
            }
        }
        pendingContactCallback = null
    }

    private val createBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson ?: return@registerForActivityResult
        pendingExportJson = null
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            onBackupResult?.invoke("Backup saved.")
        } catch (_: Exception) {
            onBackupResult?.invoke("Could not save backup file.")
        }
    }

    private val openBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val imported = BackupCodec.importRules(text)
            onImportRulesReady?.invoke(imported)
            onBackupResult?.invoke("Imported ${imported.size} rule(s).")
        } catch (_: Exception) {
            onBackupResult?.invoke("Could not read backup file.")
        }
    }

    private fun scheduleAll(rule: AutomationRule) {
        if (rule.enabled) {
            AlarmScheduler.scheduleRule(this, rule)
            GeofenceScheduler.registerRule(this, rule)
            WifiWorkScheduler.scheduleRule(this, rule)
        } else {
            cancelAll(rule.id)
        }
    }

    private fun cancelAll(ruleId: Long) {
        AlarmScheduler.cancelRule(this, ruleId)
        GeofenceScheduler.removeRule(this, ruleId)
        WifiWorkScheduler.cancelRule(this, ruleId)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = AppDatabase.get(applicationContext)

        setContent {
            PhoneAutomationsTheme {
                val scope = rememberCoroutineScope()
                var currentScreen by remember { mutableStateOf(Screen.LIBRARY) }
                var editingRule by remember { mutableStateOf<AutomationRule?>(null) }
                var showEditor by remember { mutableStateOf(false) }
                var backupMessage by remember { mutableStateOf("") }

                // Single state object loaded once from Room (never reloaded on recomposition)
                var uiState by remember { mutableStateOf(AppUiState()) }
                var permissions by remember { mutableStateOf(readPermissions()) }

                suspend fun refreshAll() {
                    val (rules, logs) = withContext(Dispatchers.IO) {
                        val r = db.ruleDao().getAll().map(RuleCodec::fromEntity)
                        val l = db.runLogDao().getRecent()
                        r to l
                    }
                    uiState = AppUiState(rules = rules, logs = logs)
                }

                onBackupResult = { backupMessage = it }
                onImportRulesReady = { imported ->
                    scope.launch {
                        imported.forEach { rule ->
                            val newId = withContext(Dispatchers.IO) {
                                db.ruleDao().upsert(RuleCodec.toEntity(rule))
                            }
                            scheduleAll(rule.copy(id = newId))
                        }
                        refreshAll()
                    }
                }

                LaunchedEffect(Unit) { refreshAll() }

                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            permissions = readPermissions()
                            scope.launch { refreshAll() }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    when {
                                        showEditor && editingRule == null -> "New Rule"
                                        showEditor -> "Edit Rule"
                                        else -> currentScreen.label
                                    }
                                )
                            },
                            actions = {
                                if (!showEditor) {
                                    TextButton(onClick = {
                                        currentScreen = Screen.LOG
                                        scope.launch { refreshAll() }
                                    }) {
                                        Text(
                                            "Log",
                                            color = if (currentScreen == Screen.LOG) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = { currentScreen = Screen.SETTINGS }) {
                                        Text(
                                            "Settings",
                                            color = if (currentScreen == Screen.SETTINGS) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                        )
                    },
                    floatingActionButton = {
                        if (!showEditor && currentScreen == Screen.LIBRARY) {
                            FloatingActionButton(
                                onClick = {
                                    editingRule = null
                                    showEditor = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Text("+")
                            }
                        }
                    },
                    bottomBar = {
                        if (!showEditor) {
                            // Clean 2-tab bottom navigation: Library and Gallery only
                            NavigationBar {
                                listOf(Screen.LIBRARY, Screen.GALLERY).forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentScreen == tab,
                                        onClick = { currentScreen = tab },
                                        icon = {},
                                        label = { Text(tab.label) },
                                    )
                                }
                            }
                        }
                    },
                ) { padding ->
                    if (showEditor) {
                        RuleEditorScreen(
                            initialRule = editingRule,
                            contentPadding = padding,
                            onCancel = { showEditor = false },
                            onRequestSmsPermission = {
                                if (!PermissionHelper.hasSmsPermission(this@MainActivity)) {
                                    requestPermission.launch(Manifest.permission.SEND_SMS)
                                }
                            },
                            onPickContact = { cb ->
                                pendingContactCallback = cb
                                val intent = Intent(
                                    Intent.ACTION_PICK,
                                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                )
                                pickContactLauncher.launch(intent)
                            },
                            onTestSos = { ownNumber, message ->
                                try {
                                    RuleActionWorker.postSosConfirmation(
                                        context = this@MainActivity,
                                        ruleName = "Test SOS",
                                        userText = message,
                                        recipients = listOf(ownNumber),
                                    )
                                } catch (_: Exception) {
                                    startActivity(PermissionHelper.notificationSettingsIntent(this@MainActivity))
                                }
                            },
                            onOpenDialer = { number ->
                                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                            },
                            onSave = { rule ->
                                scope.launch {
                                    val savedId = withContext(Dispatchers.IO) {
                                        db.ruleDao().upsert(RuleCodec.toEntity(rule))
                                    }
                                    scheduleAll(rule.copy(id = if (rule.id > 0) rule.id else savedId))
                                    refreshAll()
                                    showEditor = false
                                }
                            },
                            onDelete = { rule ->
                                scope.launch {
                                    cancelAll(rule.id)
                                    withContext(Dispatchers.IO) {
                                        db.ruleDao().delete(RuleCodec.toEntity(rule))
                                    }
                                    refreshAll()
                                    showEditor = false
                                }
                            },
                        )
                    } else {
                        when (currentScreen) {
                            Screen.LIBRARY -> RulesScreen(
                                rules = uiState.rules,
                                contentPadding = padding,
                                onToggleEnabled = { rule, enabled ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.ruleDao().setEnabled(rule.id, enabled)
                                        }
                                        scheduleAll(rule.copy(enabled = enabled))
                                        refreshAll()
                                    }
                                },
                                onRunNow = { rule ->
                                    RuleActionWorker.enqueue(this@MainActivity, rule.id, "Manual run")
                                },
                                onEditRule = { rule ->
                                    editingRule = rule
                                    showEditor = true
                                },
                            )
                            Screen.GALLERY -> GalleryScreen(
                                templates = StarterTemplates.all,
                                contentPadding = padding,
                                onAddTemplate = { tpl ->
                                    scope.launch {
                                        val rule = tpl.buildRule()
                                        val newId = withContext(Dispatchers.IO) {
                                            db.ruleDao().upsert(RuleCodec.toEntity(rule))
                                        }
                                        scheduleAll(rule.copy(id = newId))
                                        refreshAll()
                                        currentScreen = Screen.LIBRARY
                                    }
                                },
                            )
                            Screen.LOG -> LogScreen(
                                logs = uiState.logs,
                                contentPadding = padding,
                            )
                            Screen.SETTINGS -> SettingsScreen(
                                status = permissions,
                                contentPadding = padding,
                                backupMessage = backupMessage,
                                onExportBackup = {
                                    pendingExportJson = BackupCodec.exportRules(uiState.rules)
                                    createBackupLauncher.launch("phone-automations-backup.json")
                                },
                                onImportBackup = {
                                    openBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onOpenNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !PermissionHelper.hasNotificationPermission(this@MainActivity)
                                    ) {
                                        requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        startActivity(PermissionHelper.notificationSettingsIntent(this@MainActivity))
                                    }
                                },
                                onOpenExactAlarms = {
                                    startActivity(PermissionHelper.exactAlarmSettingsIntent(this@MainActivity))
                                },
                                onOpenDnd = {
                                    startActivity(PermissionHelper.dndSettingsIntent())
                                },
                                onOpenBattery = {
                                    startActivity(PermissionHelper.batterySettingsIntent())
                                },
                                onRequestLocation = {
                                    if (!PermissionHelper.hasForegroundLocation(this@MainActivity)) {
                                        requestPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    } else {
                                        startActivity(PermissionHelper.appSettingsIntent(this@MainActivity))
                                    }
                                },
                                onRequestBackgroundLocation = {
                                    if (!PermissionHelper.hasForegroundLocation(this@MainActivity)) {
                                        requestPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                        !PermissionHelper.hasBackgroundLocation(this@MainActivity)
                                    ) {
                                        requestPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                    } else {
                                        startActivity(PermissionHelper.appSettingsIntent(this@MainActivity))
                                    }
                                },
                                onRequestSms = {
                                    if (!PermissionHelper.hasSmsPermission(this@MainActivity)) {
                                        requestPermission.launch(Manifest.permission.SEND_SMS)
                                    } else {
                                        startActivity(PermissionHelper.appSettingsIntent(this@MainActivity))
                                    }
                                },
                                onOpenWriteSettings = {
                                    startActivity(PermissionHelper.writeSettingsIntent(this@MainActivity))
                                },
                                onOpenDial112 = {
                                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun readPermissions() = PermissionStatus(
        notificationsGranted = PermissionHelper.hasNotificationPermission(this),
        exactAlarmsGranted = PermissionHelper.hasExactAlarmPermission(this),
        dndGranted = PermissionHelper.hasDndAccess(this),
        batteryIgnored = PermissionHelper.isBatteryOptimizationIgnored(this),
        fgLocationGranted = PermissionHelper.hasForegroundLocation(this),
        bgLocationGranted = PermissionHelper.hasBackgroundLocation(this),
        smsGranted = PermissionHelper.hasSmsPermission(this),
        writeSettingsGranted = PermissionHelper.hasWriteSettingsPermission(this),
    )
}
