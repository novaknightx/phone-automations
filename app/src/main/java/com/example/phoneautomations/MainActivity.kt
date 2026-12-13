package com.example.phoneautomations

import android.Manifest
import android.os.Build
import android.os.Bundle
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
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.permissions.PermissionHelper
import com.example.phoneautomations.scheduler.AlarmScheduler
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

private enum class Tab(val label: String) {
    RULES("Rules"),
    LOG("Log"),
    SETTINGS("Settings"),
}

private data class AppUiState(
    val rules: List<AutomationRule> = emptyList(),
    val logs: List<RunLogEntity> = emptyList(),
)

class MainActivity : ComponentActivity() {

    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission status refreshes on resume */ }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = AppDatabase.get(applicationContext)

        setContent {
            PhoneAutomationsTheme {
                val scope = rememberCoroutineScope()
                var currentTab by remember { mutableStateOf(Tab.RULES) }
                var editingRule by remember { mutableStateOf<AutomationRule?>(null) }
                var showEditor by remember { mutableStateOf(false) }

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

                LaunchedEffect(Unit) {
                    refreshAll()
                }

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
                                        else -> currentTab.label
                                    }
                                )
                            }
                        )
                    },
                    floatingActionButton = {
                        if (!showEditor && currentTab == Tab.RULES) {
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
                            NavigationBar {
                                Tab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = {
                                            currentTab = tab
                                            if (tab == Tab.LOG) {
                                                scope.launch { refreshAll() }
                                            }
                                        },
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
                            onSave = { rule ->
                                scope.launch {
                                    val savedId = withContext(Dispatchers.IO) {
                                        db.ruleDao().upsert(RuleCodec.toEntity(rule))
                                    }
                                    val savedRule = rule.copy(id = if (rule.id > 0) rule.id else savedId)
                                    AlarmScheduler.scheduleRule(this@MainActivity, savedRule)
                                    refreshAll()
                                    showEditor = false
                                }
                            },
                            onDelete = { rule ->
                                scope.launch {
                                    AlarmScheduler.cancelRule(this@MainActivity, rule.id)
                                    withContext(Dispatchers.IO) {
                                        db.ruleDao().delete(RuleCodec.toEntity(rule))
                                    }
                                    refreshAll()
                                    showEditor = false
                                }
                            },
                        )
                    } else {
                        when (currentTab) {
                            Tab.RULES -> RulesScreen(
                                rules = uiState.rules,
                                contentPadding = padding,
                                onToggleEnabled = { rule, enabled ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.ruleDao().setEnabled(rule.id, enabled)
                                        }
                                        val updated = rule.copy(enabled = enabled)
                                        if (enabled) AlarmScheduler.scheduleRule(this@MainActivity, updated)
                                        else AlarmScheduler.cancelRule(this@MainActivity, rule.id)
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
                            Tab.LOG -> LogScreen(
                                logs = uiState.logs,
                                contentPadding = padding,
                            )
                            Tab.SETTINGS -> SettingsScreen(
                                status = permissions,
                                contentPadding = padding,
                                onOpenNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !PermissionHelper.hasNotificationPermission(this@MainActivity)
                                    ) {
                                        requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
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
    )
}
