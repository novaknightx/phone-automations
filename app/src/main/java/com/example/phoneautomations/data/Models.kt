package com.example.phoneautomations.data

enum class TriggerType(val label: String) {
    TIME("Time of day"),
    CHARGER_CONNECTED("Charger connected"),
    CHARGER_DISCONNECTED("Charger disconnected"),
    LOCATION_ENTER("Enter location"),
    LOCATION_EXIT("Leave location"),
    BATTERY_LOW("Battery low"),
    BATTERY_OKAY("Battery okay"),
    HEADSET_CONNECTED("Audio connected"),
    WIFI_CONNECTED("Wi-Fi connected"),
    // Phase 4 iOS-style triggers
    SCREEN_ON("Screen turns on"),
    SCREEN_OFF("Screen turns off"),
    AIRPLANE_ON("Airplane mode on"),
    AIRPLANE_OFF("Airplane mode off"),
    POWER_SAVER_ON("Power saver on"),
    POWER_SAVER_OFF("Power saver off"),
}

enum class RepeatMode(val label: String) {
    ONCE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Chosen weekdays"),
}

enum class RingerModeOption(val label: String) {
    RING("Ring"),
    VIBRATE("Vibrate"),
    SILENT("Silent"),
}

data class TriggerConfig(
    val hour: Int = 9,
    val minute: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.DAILY,
    /** Calendar.MONDAY (2) .. Calendar.SUNDAY (1) values */
    val weekdays: Set<Int> = emptySet(),
    // Phase 2 location geofence settings (no map view)
    val placeName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Int = 200,
)

/** Phase 3 "Only if" conditions — evaluated in pure Kotlin before actions run. */
data class RuleCondition(
    val useTimeWindow: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0,
    /** Empty means every day; otherwise Calendar.MONDAY..SUNDAY values */
    val weekdays: Set<Int> = emptySet(),
)

enum class ActionType(val label: String) {
    NOTIFICATION("Show notification"),
    MEDIA_VOLUME("Set media volume"),
    DND("Set Do Not Disturb"),
    RINGER_MODE("Set ringer mode"),
    FLASHLIGHT("Set flashlight"),
    WAIT("Wait"),
    OPEN_URL("Open web address"),
    SOS_MESSAGE("SOS message"),
    OPEN_DIALER("Open dialer"),
    // Phase 4 iOS-style actions
    SET_BRIGHTNESS("Set brightness"),
    COPY_CLIPBOARD("Copy to clipboard"),
    OPEN_APP("Open app"),
    SPEAK_TEXT("Speak text"),
    VIBRATE("Vibrate device"),
    PLAY_SOUND("Play sound"),
    EMAIL_DRAFT("Compose email"),
}

data class RuleAction(
    val type: ActionType,
    val title: String = "",
    val message: String = "",
    val volume: Int = 50,
    val dndEnabled: Boolean = true,
    val ringerMode: RingerModeOption = RingerModeOption.VIBRATE,
    val flashlightOn: Boolean = true,
    val waitSeconds: Int = 5,
    val url: String = "",
    // Phase 2 SOS (stores phone numbers only, max 5)
    val sosContacts: List<String> = emptyList(),
    val sosMessage: String = "I need help. Please check on me.",
    val ownNumber: String = "",
    // Phase 2 Dialer (never calls automatically)
    val dialNumber: String = "112",
    // Phase 4 iOS-style action fields
    val brightness: Int = 50,
    val clipboardText: String = "",
    val appPackage: String = "",
    val speakText: String = "",
    val emailTo: String = "",
    val emailSubject: String = "",
    val emailBody: String = "",
)

data class AutomationRule(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val triggerType: TriggerType,
    val triggerConfig: TriggerConfig = TriggerConfig(),
    val condition: RuleCondition = RuleCondition(),
    val actions: List<RuleAction>,
    val createdAt: Long = System.currentTimeMillis(),
)
