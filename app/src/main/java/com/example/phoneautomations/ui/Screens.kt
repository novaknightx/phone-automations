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
import com.example.phoneautomations.data.RingerModeOption
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCondition
import com.example.phoneautomations.data.RuleTemplate
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.data.TriggerConfig
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.scheduler.GeofenceValidator
import com.example.phoneautomations.sos.SosMessageBuilder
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
    val base = when (rule.triggerType) {
        TriggerType.CHARGER_CONNECTED -> "When charger connects"
        TriggerType.CHARGER_DISCONNECTED -> "When charger disconnects"
        TriggerType.BATTERY_LOW -> "When battery is low"
        TriggerType.BATTERY_OKAY -> "When battery recovers"
        TriggerType.HEADSET_CONNECTED -> "When audio connects"
        TriggerType.WIFI_CONNECTED -> "When Wi-Fi connects"
        TriggerType.SCREEN_ON -> "When screen turns on"
        TriggerType.SCREEN_OFF -> "When screen turns off"
        TriggerType.AIRPLANE_ON -> "When airplane mode turns on"
        TriggerType.AIRPLANE_OFF -> "When airplane mode turns off"
        TriggerType.POWER_SAVER_ON -> "When power saver turns on"
        TriggerType.POWER_SAVER_OFF -> "When power saver turns off"
        TriggerType.LOCATION_ENTER -> {
            val place = rule.triggerConfig.placeName.ifBlank { "saved place" }
            "When entering $place (${rule.triggerConfig.radiusMeters} m)"
        }
        TriggerType.LOCATION_EXIT -> {
            val place = rule.triggerConfig.placeName.ifBlank { "saved place" }
            "When leaving $place (${rule.triggerConfig.radiusMeters} m)"
        }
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
    return if (rule.condition.useTimeWindow) {
        val sh = rule.condition.startHour.toString().padStart(2, '0')
        val sm = rule.condition.startMinute.toString().padStart(2, '0')
        val eh = rule.condition.endHour.toString().padStart(2, '0')
        val em = rule.condition.endMinute.toString().padStart(2, '0')
        "$base · only $sh:$sm–$eh:$em"
    } else base
}

@Composable
fun GalleryScreen(
    templates: List<RuleTemplate>,
    onAddTemplate: (RuleTemplate) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(templates, key = { it.title }) { tpl ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        tpl.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tpl.triggerSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { onAddTemplate(tpl) }) {
                            Text("Add")
                        }
                    }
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
                "Tap + to create a time, charger, or location rule.",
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
    onRequestSmsPermission: () -> Unit,
    onPickContact: (onPicked: (String) -> Unit) -> Unit,
    onTestSos: (String, String) -> Unit,
    onOpenDialer: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    var name by remember(initialRule?.id) { mutableStateOf(initialRule?.name ?: "") }
    var enabled by remember(initialRule?.id) { mutableStateOf(initialRule?.enabled ?: true) }
    var triggerType by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerType ?: TriggerType.TIME) }
    var hourText by remember(initialRule?.id) { mutableStateOf((initialRule?.triggerConfig?.hour ?: 9).toString()) }
    var minuteText by remember(initialRule?.id) { mutableStateOf((initialRule?.triggerConfig?.minute ?: 0).toString()) }
    var repeatMode by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerConfig?.repeatMode ?: RepeatMode.DAILY) }
    var weekdays by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerConfig?.weekdays ?: emptySet()) }

    // Location fields (no map view in Phase 2)
    var placeName by remember(initialRule?.id) { mutableStateOf(initialRule?.triggerConfig?.placeName ?: "") }
    var latText by remember(initialRule?.id) {
        mutableStateOf(if ((initialRule?.triggerConfig?.latitude ?: 0.0) != 0.0) initialRule!!.triggerConfig.latitude.toString() else "")
    }
    var lonText by remember(initialRule?.id) {
        mutableStateOf(if ((initialRule?.triggerConfig?.longitude ?: 0.0) != 0.0) initialRule!!.triggerConfig.longitude.toString() else "")
    }
    var radiusMeters by remember(initialRule?.id) {
        mutableStateOf(GeofenceValidator.clampRadius(initialRule?.triggerConfig?.radiusMeters ?: 200))
    }

    // Phase 3 "Only if" condition state
    var useTimeWindow by remember(initialRule?.id) { mutableStateOf(initialRule?.condition?.useTimeWindow ?: false) }
    var condStartHour by remember(initialRule?.id) { mutableStateOf((initialRule?.condition?.startHour ?: 22).toString()) }
    var condEndHour by remember(initialRule?.id) { mutableStateOf((initialRule?.condition?.endHour ?: 7).toString()) }
    var condWeekdays by remember(initialRule?.id) { mutableStateOf(initialRule?.condition?.weekdays ?: emptySet()) }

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
            val triggerNote = when (triggerType) {
                TriggerType.WIFI_CONNECTED ->
                    "Runs once when unmetered Wi-Fi connects (uses WorkManager constraints, zero battery polling)."
                TriggerType.SCREEN_ON, TriggerType.SCREEN_OFF, TriggerType.HEADSET_CONNECTED ->
                    "Android blocks this trigger in the background without an always-on service. Kept zero-battery; you can always test via Run now."
                else -> null
            }
            if (triggerNote != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    triggerNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

        if (GeofenceValidator.isLocationTrigger(triggerType)) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Place details", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = placeName,
                            onValueChange = { placeName = it },
                            label = { Text("Place name (e.g. Home)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = latText,
                                onValueChange = { latText = it },
                                label = { Text("Latitude") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = lonText,
                                onValueChange = { lonText = it },
                                label = { Text("Longitude") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text("Radius: $radiusMeters m (100–1000 m)")
                        Slider(
                            value = radiusMeters.toFloat(),
                            onValueChange = { radiusMeters = GeofenceValidator.clampRadius(it.toInt()) },
                            valueRange = GeofenceValidator.MIN_RADIUS_METERS.toFloat()..GeofenceValidator.MAX_RADIUS_METERS.toFloat(),
                        )
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Only run during specific hours", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = useTimeWindow, onCheckedChange = { useTimeWindow = it })
                    }
                    if (useTimeWindow) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = condStartHour,
                                onValueChange = { condStartHour = it.filter(Char::isDigit).take(2) },
                                label = { Text("Start hour (0–23)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = condEndHour,
                                onValueChange = { condEndHour = it.filter(Char::isDigit).take(2) },
                                label = { Text("End hour (0–23)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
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
            var newNumber by remember { mutableStateOf("") }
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
                        ActionType.RINGER_MODE -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RingerModeOption.entries.forEach { mode ->
                                    FilterChip(
                                        selected = action.ringerMode == mode,
                                        onClick = {
                                            actions = actions.toMutableList().also { it[index] = action.copy(ringerMode = mode) }
                                        },
                                        label = { Text(mode.label) },
                                    )
                                }
                            }
                        }
                        ActionType.FLASHLIGHT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (action.flashlightOn) "Turn flashlight ON" else "Turn flashlight OFF")
                                Switch(
                                    checked = action.flashlightOn,
                                    onCheckedChange = { v ->
                                        actions = actions.toMutableList().also { it[index] = action.copy(flashlightOn = v) }
                                    },
                                )
                            }
                        }
                        ActionType.WAIT -> {
                            Text("Pause for ${action.waitSeconds} second${if (action.waitSeconds == 1) "" else "s"}")
                            Slider(
                                value = action.waitSeconds.toFloat(),
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also {
                                        it[index] = action.copy(waitSeconds = v.toInt().coerceIn(1, 30))
                                    }
                                },
                                valueRange = 1f..30f,
                            )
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
                        ActionType.SOS_MESSAGE -> {
                            Text(
                                "Always asks via notification first (60s timeout). Never sends automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = action.sosMessage,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(sosMessage = v) }
                                },
                                label = { Text("SOS message text") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Contacts (${action.sosContacts.size}/${SosMessageBuilder.MAX_CONTACTS}, numbers only)")
                            action.sosContacts.forEachIndexed { cIdx, num ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(num)
                                    TextButton(onClick = {
                                        val next = action.sosContacts.toMutableList().also { it.removeAt(cIdx) }
                                        actions = actions.toMutableList().also { it[index] = action.copy(sosContacts = next) }
                                    }) { Text("Remove") }
                                }
                            }
                            if (action.sosContacts.size < SosMessageBuilder.MAX_CONTACTS) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newNumber,
                                        onValueChange = { newNumber = it },
                                        label = { Text("Phone number") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(onClick = {
                                        val trimmed = newNumber.trim()
                                        if (trimmed.isNotEmpty()) {
                                            val next = SosMessageBuilder.sanitizeContacts(action.sosContacts + trimmed)
                                            actions = actions.toMutableList().also { it[index] = action.copy(sosContacts = next) }
                                            newNumber = ""
                                        }
                                    }) { Text("Add") }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onPickContact { picked ->
                                            val next = SosMessageBuilder.sanitizeContacts(action.sosContacts + picked)
                                            actions = actions.toMutableList().also { it[index] = action.copy(sosContacts = next) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Pick from contacts") }
                            }
                            OutlinedTextField(
                                value = action.ownNumber,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(ownNumber = v) }
                                },
                                label = { Text("Your own number (for Test SOS)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val own = action.ownNumber.trim()
                                    if (own.isEmpty()) {
                                        errorMessage = "Enter your own number first to send a Test SOS."
                                    } else {
                                        errorMessage = ""
                                        onTestSos(own, action.sosMessage)
                                    }
                                }) { Text("Test SOS") }
                                OutlinedButton(onClick = { onOpenDialer("112") }) {
                                    Text("Dial 112")
                                }
                            }
                        }
                        ActionType.OPEN_DIALER -> {
                            Text(
                                "Opens the phone dialer only. You press call yourself.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = action.dialNumber,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(dialNumber = v) }
                                },
                                label = { Text("Number to prefill") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(onClick = {
                                actions = actions.toMutableList().also { it[index] = action.copy(dialNumber = "112") }
                            }) { Text("Use emergency number 112") }
                        }
                        ActionType.SET_BRIGHTNESS -> {
                            Text("Brightness: ${action.brightness}%")
                            Slider(
                                value = action.brightness.toFloat(),
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(brightness = v.toInt()) }
                                },
                                valueRange = 0f..100f,
                            )
                        }
                        ActionType.COPY_CLIPBOARD -> {
                            OutlinedTextField(
                                value = action.clipboardText,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(clipboardText = v) }
                                },
                                label = { Text("Text to copy") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ActionType.OPEN_APP -> {
                            OutlinedTextField(
                                value = action.appPackage,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(appPackage = v) }
                                },
                                label = { Text("App package (e.g. com.android.chrome)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ActionType.SPEAK_TEXT -> {
                            OutlinedTextField(
                                value = action.speakText,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(speakText = v) }
                                },
                                label = { Text("Text to speak aloud") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ActionType.VIBRATE -> {
                            Text(
                                "Gives a short 300 ms vibration pulse.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ActionType.PLAY_SOUND -> {
                            Text(
                                "Plays the default notification sound.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ActionType.EMAIL_DRAFT -> {
                            OutlinedTextField(
                                value = action.emailTo,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(emailTo = v) }
                                },
                                label = { Text("To (email address)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = action.emailSubject,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(emailSubject = v) }
                                },
                                label = { Text("Subject") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = action.emailBody,
                                onValueChange = { v ->
                                    actions = actions.toMutableList().also { it[index] = action.copy(emailBody = v) }
                                },
                                label = { Text("Message body") },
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
                    OutlinedButton(onClick = {
                        actions = actions + RuleAction(type = t)
                        if (t == ActionType.SOS_MESSAGE) onRequestSmsPermission()
                    }) {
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
                        val lat = latText.toDoubleOrNull() ?: 0.0
                        val lon = lonText.toDoubleOrNull() ?: 0.0
                        if (GeofenceValidator.isLocationTrigger(triggerType)) {
                            if (latText.isBlank() || lonText.isBlank() || !GeofenceValidator.isValidCoordinates(lat, lon)) {
                                errorMessage = "Enter valid latitude (-90 to 90) and longitude (-180 to 180)."
                                return@Button
                            }
                        }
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
                                placeName = placeName.trim(),
                                latitude = lat,
                                longitude = lon,
                                radiusMeters = GeofenceValidator.clampRadius(radiusMeters),
                            ),
                            condition = RuleCondition(
                                useTimeWindow = useTimeWindow,
                                startHour = condStartHour.toIntOrNull()?.coerceIn(0, 23) ?: 22,
                                endHour = condEndHour.toIntOrNull()?.coerceIn(0, 23) ?: 7,
                                weekdays = condWeekdays,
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
    val fgLocationGranted: Boolean,
    val bgLocationGranted: Boolean,
    val smsGranted: Boolean,
    val writeSettingsGranted: Boolean,
)

@Composable
fun SettingsScreen(
    status: PermissionStatus,
    onOpenNotifications: () -> Unit,
    onOpenExactAlarms: () -> Unit,
    onOpenDnd: () -> Unit,
    onOpenBattery: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestBackgroundLocation: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onOpenDial112: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    backupMessage: String,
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
            PermissionRow("Notifications", status.notificationsGranted, "Needed to show alerts and SOS confirmation.", onOpenNotifications)
        }
        item {
            PermissionRow("Exact alarms", status.exactAlarmsGranted, "Needed so time rules fire on the exact minute.", onOpenExactAlarms)
        }
        item {
            PermissionRow("Do Not Disturb access", status.dndGranted, "Needed to turn Do Not Disturb on or off.", onOpenDnd)
        }
        item {
            PermissionRow("Location (while using)", status.fgLocationGranted, "Step 1: allow precise location while using the app.", onRequestLocation)
        }
        item {
            PermissionRow("Location (all the time)", status.bgLocationGranted, "Step 2: choose Allow all the time so geofences fire when closed.", onRequestBackgroundLocation)
        }
        item {
            PermissionRow("SMS (for SOS)", status.smsGranted, "Only used after you tap Send on an SOS notification.", onRequestSms)
        }
        item {
            PermissionRow("Modify system settings", status.writeSettingsGranted, "Needed only to change screen brightness.", onOpenWriteSettings)
        }
        item {
            PermissionRow("Battery optimization", status.batteryIgnored, "Helps rules run on time when the screen is off.", onOpenBattery)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                    Text("Export backup")
                }
                OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                    Text("Import backup")
                }
            }
            if (backupMessage.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(backupMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedButton(onClick = onOpenDial112, modifier = Modifier.fillMaxWidth()) {
                Text("Emergency dialer (112)")
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("OxygenOS background guide", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "1. Open Settings > Apps > App management > Phone Automations > Battery usage, and turn on Allow background activity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "2. Tap Battery optimization above and set Phone Automations to Don't optimize so the phone does not delay your time, charger, or location rules.",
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
