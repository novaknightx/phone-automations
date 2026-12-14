package com.example.phoneautomations.data

/** Ready-made Gallery templates users can add with one tap. */
data class RuleTemplate(
    val title: String,
    val description: String,
    val triggerSummary: String,
    val buildRule: () -> AutomationRule,
)

object StarterTemplates {
    val all: List<RuleTemplate> = listOf(
        RuleTemplate(
            title = "Bedtime Quiet",
            description = "Turn Do Not Disturb on and set media volume low every night.",
            triggerSummary = "Daily at 22:30",
        ) {
            AutomationRule(
                name = "Bedtime Quiet",
                triggerType = TriggerType.TIME,
                triggerConfig = TriggerConfig(hour = 22, minute = 30, repeatMode = RepeatMode.DAILY),
                actions = listOf(
                    RuleAction(ActionType.DND, dndEnabled = true),
                    RuleAction(ActionType.MEDIA_VOLUME, volume = 15),
                    RuleAction(ActionType.NOTIFICATION, title = "Bedtime mode", message = "DND on, volume set to 15%."),
                ),
            )
        },
        RuleTemplate(
            title = "Charger Connected Alert",
            description = "Shows a quiet notification whenever your charger plugs in.",
            triggerSummary = "When charger connects",
        ) {
            AutomationRule(
                name = "Charger Alert",
                triggerType = TriggerType.CHARGER_CONNECTED,
                actions = listOf(
                    RuleAction(ActionType.NOTIFICATION, title = "Charging", message = "Charger connected."),
                ),
            )
        },
        RuleTemplate(
            title = "Low Battery Saver",
            description = "Switches phone to Vibrate and lowers media volume when battery is low.",
            triggerSummary = "When battery is low",
        ) {
            AutomationRule(
                name = "Low Battery Saver",
                triggerType = TriggerType.BATTERY_LOW,
                actions = listOf(
                    RuleAction(ActionType.RINGER_MODE, ringerMode = RingerModeOption.VIBRATE),
                    RuleAction(ActionType.MEDIA_VOLUME, volume = 20),
                    RuleAction(ActionType.NOTIFICATION, title = "Battery low", message = "Volume lowered to save power."),
                ),
            )
        },
        RuleTemplate(
            title = "Headphones Safe Volume",
            description = "Sets media volume to 40% whenever audio connects.",
            triggerSummary = "When audio connects",
        ) {
            AutomationRule(
                name = "Headphones Safe Volume",
                triggerType = TriggerType.HEADSET_CONNECTED,
                actions = listOf(
                    RuleAction(ActionType.MEDIA_VOLUME, volume = 40),
                ),
            )
        },
        RuleTemplate(
            title = "Night Wi-Fi Quiet",
            description = "When connecting to Wi-Fi between 22:00 and 07:00, switch to Vibrate.",
            triggerSummary = "On Wi-Fi (only 22:00–07:00)",
        ) {
            AutomationRule(
                name = "Night Wi-Fi Quiet",
                triggerType = TriggerType.WIFI_CONNECTED,
                condition = RuleCondition(useTimeWindow = true, startHour = 22, startMinute = 0, endHour = 7, endMinute = 0),
                actions = listOf(
                    RuleAction(ActionType.RINGER_MODE, ringerMode = RingerModeOption.VIBRATE),
                ),
            )
        },
        RuleTemplate(
            title = "Flashlight Helper",
            description = "Turns the flashlight on, waits 15 seconds, then turns it off.",
            triggerSummary = "Manual / quick run",
        ) {
            AutomationRule(
                name = "Flashlight Helper",
                triggerType = TriggerType.CHARGER_DISCONNECTED,
                enabled = false,
                actions = listOf(
                    RuleAction(ActionType.FLASHLIGHT, flashlightOn = true),
                    RuleAction(ActionType.WAIT, waitSeconds = 15),
                    RuleAction(ActionType.FLASHLIGHT, flashlightOn = false),
                ),
            )
        },
        RuleTemplate(
            title = "Power Saver Dim",
            description = "Dims brightness to 25% and vibrates when Power Saver turns on.",
            triggerSummary = "When power saver turns on",
        ) {
            AutomationRule(
                name = "Power Saver Dim",
                triggerType = TriggerType.POWER_SAVER_ON,
                actions = listOf(
                    RuleAction(ActionType.SET_BRIGHTNESS, brightness = 25),
                    RuleAction(ActionType.VIBRATE),
                ),
            )
        },
        RuleTemplate(
            title = "Airplane Welcome",
            description = "Plays a sound and speaks a reminder when Airplane mode turns off.",
            triggerSummary = "When airplane mode turns off",
        ) {
            AutomationRule(
                name = "Airplane Welcome",
                triggerType = TriggerType.AIRPLANE_OFF,
                actions = listOf(
                    RuleAction(ActionType.PLAY_SOUND),
                    RuleAction(ActionType.SPEAK_TEXT, speakText = "Airplane mode is off. You are back online."),
                ),
            )
        },
    )
}
