package com.example.phoneautomations.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.RepeatMode
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.data.TriggerConfig
import com.example.phoneautomations.data.TriggerType
import java.util.Calendar
import java.util.Date

private val WEEKDAY_OPTIONS = listOf(
    Calendar.MONDAY to "Mon",
    Calendar.TUESDAY to "Tue",
    Calendar.WEDNESDAY to "Wed",
    Calendar.THURSDAY to "Thu",
    Calendar.FRIDAY to "Fri",
    Calendar.SATURDAY to "Sat",
    Calendar.SUNDAY to "Sun",
)

fun describeTrigger(rule: AutomationRule): String {
    return when (rule.triggerType) {
        TriggerType.CHARGER_CONNECTED -> "When charger connects"
        TriggerType.CHARGER_DISCONNECTED -> "When charger disconnects"
        TriggerType.TIME -> {
            val h = rule.triggerConfig.hour.toString().padStart(2, '0')
            val m = rule.triggerConfig.minute.toString().padStart(2, '0')
            when (rule.triggerConfig.repeatMode) {
                RepeatMode.ONCE -> "Once at $h:$m"
                RepeatMode.DAILY -> "Daily at $h:$m"
                RepeatMode.WEEKDAYS -> {
                    val labels = WEEKDAY_OPTIONS
                        .filter { it.first in rule.triggerConfig.weekdays }
                        .joinToString(", ") { it.second }
                    if (labels.isBlank()) "Weekdays at $h:$m" else "$labels at $h:$m"
                }
            }
        }
    }
}

@Composable
fun RulesScreen(
    rules: List<AutomationRule>,
    onToggleEnabled: (AutomationRule, Boolean) -> Unit,
    onRunNow: (AutomationRule) -> Unit,
    onEditRule: (AutomationRule) -> Unit,
    contentPadding: PaddingValues,
) {
    if (rules.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No rules yet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap + to create a time or charger rule.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(rules, key = { it.id }) { rule ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditRule(rule) },
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                describeTrigger(rule),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleEnabled(rule, it) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${rule.actions.size} action${if (rule.actions.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = { onRunNow(rule) }) {
                            Text("Run now")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditorScreen(
    initialRule: AutomationRule?,
    onSave: (AutomationRule) -> Unit,
    onDelete: (AutomationRule) -> Unit,
    onCancel: () -> Unit,
    contentPadding: PaddingValues,
) {
    var name by remember(initialRule?.id) { mutableStateOf(initialRule?.name ?: "") }
    var enabled by remember(initialRule?.id) { mutableStateOf(initialRule?.enabled ?: true) }
    var triggerType by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerType ?: TriggerType.TIME) }
    var hourText by remember(initialRule?.id) { mutableStateOf((initialRule?.triggerConfig?.hour ?: 9).toString()) }
    var minuteText by remember(initialRule?.id) { mutableStateOf((initialRule?.triggerConfig?.minute ?: 0).toString()) }
    var repeatMode by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerConfig?.repeatMode ?: RepeatMode.DAILY) }
    var weekdays by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerConfig?.weekdays ?: emptySet()) }
    var actions by remember(initialRule?.id) {
        mutableStateOf(
            initialRule?.actions?.ifEmpty { listOf(RuleAction(ActionType.NOTIFICATION, title = "Rule ran", message = "Done")) }
                ?: listOf(RuleAction(ActionType.NOTIFICATION, title = "Rule ran", message = "Done"))
        )
    }
    var errorMessage by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rule name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Text("Trigger", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TriggerType.entries.forEach { t ->
                    FilterChip(
                        selected = triggerType == t,
                        onClick = { triggerType = t },
                        label = { Text(t.label) },
                    )
                }
            }
        }

        if (triggerType == TriggerType.TIME) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0–23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minute (0–59)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatMode.entries.forEach { mode ->
                        FilterChip(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            label = { Text(mode.label) },
                        )
                    }
                }
                if (repeatMode == RepeatMode.WEEKDAYS) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEKDAY_OPTIONS.forEach { (calDay, label) ->
                            val selected = calDay in weekdays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    weekdays = if (selected) weekdays - calDay else weekdays + calDay
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
            Text("Actions", style = MaterialTheme.typography.titleSmall)
        }

        items(actions.size) { index ->
            val action = actions[index]
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(action.type.label, style = MaterialTheme.typography.titleSmall)
                        if (actions.size > 1) {
                            TextButton(onClick = {
                                actions = actions.toMutableList().also { it.removeAt(index) }
                            }) { Text("Remove") }
                        }
                    }
                    when (action.type) {
                        ActionType.NOTIFICATION -> {
                            OutlinedTextField(
                                value = action.title,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(title = v) }
                                },
                                label = { Text("Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = action.message,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(message = v) }
                                },
                                label = { Text("Message") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ActionType.MEDIA_VOLUME -> {
                            Text("Volume: ${action.volume}%")
                            Slider(
                                value = action.volume.toFloat(),
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(volume = v.toInt()) }
                                },
                                valueRange = 0f..100f,
                            )
                        }
                        ActionType.DND -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (action.dndEnabled) "Turn Do Not Disturb ON" else "Turn Do Not Disturb OFF")
                                Switch(
                                    checked = action.dndEnabled,
                                    onCheckedChange = { v ->
                                        actions = actions.toMutableList().also { it[index] = action.copy(dndEnabled = v) }
                                    },
                                )
                            }
                        }
                        ActionType.OPEN_URL -> {
                            OutlinedTextField(
                                value = action.url,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(url = v) }
                                },
                                label = { Text("Web address (http or https)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionType.entries.forEach { t ->
                    OutlinedButton(onClick = { actions = actions + RuleAction(type = t) }) {
                        Text("+ ${t.label}")
                    }
                }
            }
        }

        if (errorMessage.isNotBlank()) {
            item {
                Text(errorMessage, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            errorMessage = "Please enter a rule name."
                            return@Button
                        }
                        val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 9
                        val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        val badUrl = actions.firstOrNull {
                            it.type == ActionType.OPEN_URL &&
                                !it.url.trim().startsWith("http://", ignoreCase = true) &&
                                !it.url.trim().startsWith("https://", ignoreCase = true)
                        }
                        if (badUrl != null) {
                            errorMessage = "Web addresses must start with http:// or https://."
                            return@Button
                        }
                        val saved = AutomationRule(
                            id = initialRule?.id ?: 0,
                            name = trimmedName,
                            enabled = enabled,
                            triggerType = triggerType,
                            triggerConfig = TriggerConfig(
                                hour = hour,
                                minute = minute,
                                repeatMode = repeatMode,
                                weekdays = weekdays,
                            ),
                            actions = actions,
                            createdAt = initialRule?.createdAt ?: System.currentTimeMillis(),
                        )
                        onSave(saved)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save")
                }
            }
            if (initialRule != null && initialRule.id > 0L) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { onDelete(initialRule) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Delete rule", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun LogScreen(
    logs: List<RunLogEntity>,
    contentPadding: PaddingValues,
) {
    if (logs.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No runs yet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "When a rule runs, it will appear here (up to 100 entries).",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(logs, key = { it.id }) { log ->
            val timeText = DateFormat.format("MMM d, HH:mm:ss", Date(log.timestamp)).toString()
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(log.ruleName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            timeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Trigger: ${log.triggerFired}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        log.result,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (log.result == "Success") MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

data class PermissionStatus(
    val notificationsGranted: Boolean,
    val exactAlarmsGranted: Boolean,
    val dndGranted: Boolean,
    val batteryIgnored: Boolean,
)

@Composable
fun SettingsScreen(
    status: PermissionStatus,
    onOpenNotifications: () -> Unit,
    onOpenExactAlarms: () -> Unit,
    onOpenDnd: () -> Unit,
    onOpenBattery: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Permissions", style = MaterialTheme.typography.titleMedium)
        }
        item {
            PermissionRow("Notifications", status.notificationsGranted, "Needed to show notification actions.", onOpenNotifications)
        }
        item {
            PermissionRow("Exact alarms", status.exactAlarmsGranted, "Needed so time rules fire on the exact minute.", onOpenExactAlarms)
        }
        item {
            PermissionRow("Do Not Disturb access", status.dndGranted, "Needed to turn Do Not Disturb on or off.", onOpenDnd)
        }
        item {
            PermissionRow("Battery optimization", status.batteryIgnored, "Helps rules run on time when the screen is off.", onOpenBattery)
        }
        item {
            Spacer(Modifier.height(6.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("OxygenOS background guide", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "1. Open Settings > Apps > App management > Phone Automations > Battery usage, and turn on Allow background activity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "2. Tap Battery optimization above and set Phone Automations to Don't optimize so the phone does not delay your time or charger rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "3. Keep Auto-launch enabled if OxygenOS shows that option. The app uses zero polling and stays asleep between events.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    desc: String,
    onOpen: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (granted) "Allowed" else desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedButton(onClick = onOpen) {
                Text(if (granted) "Open" else "Allow")
            }
        }
    }
}
