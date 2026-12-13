package com.example.phoneautomations

import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.RepeatMode
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.TriggerConfig
import com.example.phoneautomations.data.TriggerType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class RuleCodecTest {

    @Test
    fun ruleSaveAndLoadRoundTrip_preservesAllFields() {
        val original = AutomationRule(
            id = 42L,
            name = "Bedtime Quiet",
            enabled = true,
            triggerType = TriggerType.TIME,
            triggerConfig = TriggerConfig(
                hour = 22,
                minute = 30,
                repeatMode = RepeatMode.WEEKDAYS,
                weekdays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY),
            ),
            actions = listOf(
                RuleAction(ActionType.NOTIFICATION, title = "Good night", message = "DND enabled"),
                RuleAction(ActionType.MEDIA_VOLUME, volume = 15),
                RuleAction(ActionType.DND, dndEnabled = true),
                RuleAction(ActionType.OPEN_URL, url = "https://example.com"),
            ),
            createdAt = 1_700_000_000_000L,
        )

        val entity = RuleCodec.toEntity(original)
        val restored = RuleCodec.fromEntity(entity)

        assertEquals(original.id, restored.id)
        assertEquals(original.name, restored.name)
        assertEquals(original.enabled, restored.enabled)
        assertEquals(original.triggerType, restored.triggerType)
        assertEquals(original.triggerConfig, restored.triggerConfig)
        assertEquals(original.actions, restored.actions)
        assertEquals(original.createdAt, restored.createdAt)
    }
}
