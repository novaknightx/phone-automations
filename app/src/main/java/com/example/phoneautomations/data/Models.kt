package com.example.phoneautomations.data

enum class TriggerType(val label: String) {
    TIME("Time of day"),
    CHARGER_CONNECTED("Charger connected"),
    CHARGER_DISCONNECTED("Charger disconnected"),
}

enum class RepeatMode(val label: String) {
    ONCE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Chosen weekdays"),
}

data class TriggerConfig(
    val hour: Int = 9,
    val minute: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.DAILY,
    /** Calendar.MONDAY (2) .. Calendar.SUNDAY (1) values */
    val weekdays: Set<Int> = emptySet(),
)

enum class ActionType(val label: String) {
    NOTIFICATION("Show notification"),
    MEDIA_VOLUME("Set media volume"),
    DND("Set Do Not Disturb"),
    OPEN_URL("Open web address"),
}

data class RuleAction(
    val type: ActionType,
    val title: String = "",
    val message: String = "",
    val volume: Int = 50,
    val dndEnabled: Boolean = true,
    val url: String = "",
)

data class AutomationRule(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val triggerType: TriggerType,
    val triggerConfig: TriggerConfig = TriggerConfig(),
    val actions: List<RuleAction>,
    val createdAt: Long = System.currentTimeMillis(),
)
